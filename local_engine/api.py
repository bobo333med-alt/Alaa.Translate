"""FastAPI endpoints for the offline translation engine."""
from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field

from .translation import (
    LocalTranslationUnavailable,
    installed_languages,
    translate_text,
)

router = APIRouter(prefix="/local-engine", tags=["Local AI Engine"])


class LocalTranslateRequest(BaseModel):
    text: str = Field(min_length=1, max_length=10000)
    source: str = Field(min_length=2, max_length=12)
    target: str = Field(min_length=2, max_length=12)


@router.get("/status")
def local_engine_status():
    try:
        languages = installed_languages()
        available = bool(languages)
        return {
            "engine": "argos-translate",
            "mode": "offline",
            "available": available,
            "installed_languages": [
                language.model_dump() if hasattr(language, "model_dump") else language.__dict__
                for language in languages
            ],
            **({} if available else {
                "reason": "Argos is installed, but no language packages are installed locally."
            }),
        }
    except LocalTranslationUnavailable as exc:
        return {
            "engine": "argos-translate",
            "mode": "offline",
            "available": False,
            "installed_languages": [],
            "reason": str(exc),
        }


@router.get("/languages")
def local_engine_languages():
    try:
        return {"languages": [language.__dict__ for language in installed_languages()]}
    except LocalTranslationUnavailable as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc


@router.post("/translate")
def local_translate(request: LocalTranslateRequest):
    try:
        result = translate_text(request.text, request.source, request.target)
        return {
            "source": request.source,
            "target": request.target,
            "original": request.text,
            "translated": result,
            "engine": "argos-translate",
            "mode": "offline",
        }
    except LocalTranslationUnavailable as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
