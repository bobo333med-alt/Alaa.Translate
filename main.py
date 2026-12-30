from fastapi import FastAPI, UploadFile, File, Form
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from typing import List, Optional
import os
import uvicorn
from groq import Groq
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

# إعداد Groq (يقرأ المفتاح من إعدادات Render)
GROQ_API_KEY = os.environ.get("GROQ_API_KEY", "")
client = Groq(api_key=GROQ_API_KEY)

class ChatRequest(BaseModel):
    messages: List[dict]
    is_translation: Optional[bool] = False
    session_id: Optional[str] = None

# مسار الدردشة والترجمة النصية
@app.post("/chat")
async def chat_endpoint(request: ChatRequest):
    try:
        # تم تحديث النموذج إلى النسخة الجديدة
        completion = client.chat.completions.create(
            model="llama3-8b-8192",
            messages=request.messages,
            temperature=0.7,
            max_tokens=1024,
        )
        reply = completion.choices[0].message.content
        return {"reply": reply}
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
        file_location = f"temp_{file.filename}"
        with open(file_location, "wb") as buffer:
            buffer.write(await file.read())
        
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
    except Exception as e:
        return {"original": "", "translated": f"Error: {str(e)}"}

# مسار التأكد من عمل الخادم
@app.get("/health")
def health_check():
    return {"status": "ok", "message": "Server is awake"}
