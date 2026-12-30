"""Offline machine translation adapter powered by Argos Translate.

This module never calls a remote translation API. It only uses language
packages already installed on the host/device.
"""
from __future__ import annotations

from dataclasses import dataclass
from typing import Any


@dataclass(frozen=True)
class LanguageInfo:
    code: str
    name: str


class LocalTranslationUnavailable(RuntimeError):
    """Raised when Argos Translate or a requested language pair is missing."""


def _argos_modules() -> tuple[Any, Any]:
    try:
        import argostranslate.translate as translate
        import argostranslate.package as package
    except ImportError as exc:
        raise LocalTranslationUnavailable(
            "Argos Translate is not installed. Install requirements-local.txt "
            "and add the required language packages."
        ) from exc
    return translate, package


def installed_languages() -> list[LanguageInfo]:
    translate, _ = _argos_modules()
    return [
        LanguageInfo(code=language.code, name=language.name)
        for language in translate.get_installed_languages()
    ]


def translate_text(text: str, source: str, target: str) -> str:
    if not text or not text.strip():
        raise ValueError("Text must not be empty.")
    if source == target:
        return text
    translate, _ = _argos_modules()
    languages = {language.code: language for language in translate.get_installed_languages()}
    if source not in languages or target not in languages:
        raise LocalTranslationUnavailable(
            f"Language pair {source}->{target} is not installed locally."
        )
    translation = languages[source].get_translation(languages[target])
    if translation is None:
        raise LocalTranslationUnavailable(
            f"No local translation package is installed for {source}->{target}."
        )
    result = translation.translate(text)
    if not isinstance(result, str) or not result.strip():
        raise RuntimeError("The local translation model returned an empty result.")
    return result
