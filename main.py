from fastapi import FastAPI, UploadFile, File, Form, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from typing import List, Optional
import os
import tempfile
import uvicorn
from local_engine.api import router as local_engine_router

# إعداد التطبيق مع تعطيل إعادة التوجيه
app = FastAPI(redirect_slashes=False)

# Offline-first engine routes; independent of the existing Groq routes.
app.include_router(local_engine_router)

# إعدادات CORS للسماح بالاتصال من الواجهة
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Groq remains an optional legacy fallback. Local-engine routes do not use it.
_groq_client = None

def get_groq_client():
    global _groq_client
    api_key = os.environ.get("GROQ_API_KEY", "").strip()
    if not api_key:
        return None
    if _groq_client is None:
        from groq import Groq
        _groq_client = Groq(api_key=api_key)
    return _groq_client

class ChatRequest(BaseModel):
    messages: List[dict]
    is_translation: Optional[bool] = False
    session_id: Optional[str] = None

# مسار الدردشة والترجمة النصية
@app.post("/chat")
async def chat_endpoint(request: ChatRequest):
    try:
        client = get_groq_client()
        if client is None:
            raise HTTPException(status_code=503, detail="Groq is not configured. Use the local engine endpoints.")
        # تم تحديث النموذج إلى النسخة الجديدة
        completion = client.chat.completions.create(
            model="llama3-8b-8192",
            messages=request.messages,
            temperature=0.7,
            max_tokens=1024,
        )
        reply = completion.choices[0].message.content
        return {"reply": reply}
    except HTTPException:
        raise
    except Exception as e:
        return {"reply": f"Error from Groq: {str(e)}"}

# مسار تحويل الصوت إلى نص وترجمته
@app.post("/transcribe")
async def transcribe_endpoint(
    file: UploadFile = File(...),
    target_lang: str = Form("en"),
    language: str = Form("ar"),
    duration_ms: str = Form("0")
):
    try:
        client = get_groq_client()
        if client is None:
            raise HTTPException(status_code=503, detail="Groq is not configured. The local speech engine is not available yet.")
        audio_bytes = await file.read(20 * 1024 * 1024 + 1)
        if not audio_bytes or len(audio_bytes) > 20 * 1024 * 1024:
            raise HTTPException(status_code=413, detail="Audio file is empty or exceeds the 20 MB limit.")
        suffix = ".mp4" if (file.filename or "").lower().endswith((".mp4", ".m4a")) else ".webm"
        with tempfile.NamedTemporaryFile(prefix="alaa_audio_", suffix=suffix, delete=False) as tmp:
            file_location = tmp.name
            tmp.write(audio_bytes)
        
        with open(file_location, "rb") as audio_file:
            transcription = client.audio.transcriptions.create(
                file=(file_location, audio_file.read()),
                model="whisper-large-v3",
                response_format="verbose_json",
            )
        
        os.remove(file_location)
        original_text = transcription.text
        
        # ترجمة النص المستخرج
        translation_completion = client.chat.completions.create(
          model="llama3-8b-8192",
            messages=[
                {"role": "system", "content": f"Translate the following text to {target_lang}. Output ONLY the translation."},
                {"role": "user", "content": original_text}
            ]
        )
        
        translated_text = translation_completion.choices[0].message.content
        
        return {
            "original": original_text,
            "translated": translated_text
        }
    except HTTPException:
        raise
    except Exception as e:
        return {"original": "", "translated": f"Error: {str(e)}"}
    finally:
        if "file_location" in locals() and os.path.exists(file_location):
            os.remove(file_location)

# مسار التأكد من عمل الخادم
@app.get("/health")
def health_check():
    return {"status": "ok", "message": "Server is awake"}
