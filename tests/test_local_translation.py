import sys
import types

import pytest

from local_engine import translation


class FakeTranslation:
    def translate(self, text):
        return "translated:" + text


class FakeLanguage:
    def __init__(self, code, name):
        self.code = code
        self.name = name

    def get_translation(self, target):
        if self.code == "en" and target.code == "fr":
            return FakeTranslation()
        return None


def install_fake_argos(monkeypatch):
    source = FakeLanguage("en", "English")
    target = FakeLanguage("fr", "French")
    translate_module = types.ModuleType("argostranslate.translate")
    translate_module.get_installed_languages = lambda: [source, target]
    package_module = types.ModuleType("argostranslate.package")
    root_module = types.ModuleType("argostranslate")
    root_module.translate = translate_module
    root_module.package = package_module
    monkeypatch.setitem(sys.modules, "argostranslate", root_module)
    monkeypatch.setitem(sys.modules, "argostranslate.translate", translate_module)
    monkeypatch.setitem(sys.modules, "argostranslate.package", package_module)


def test_local_translation_uses_installed_pair(monkeypatch):
    install_fake_argos(monkeypatch)
    assert translation.translate_text("hello", "en", "fr") == "translated:hello"


def test_same_language_returns_original_without_model(monkeypatch):
    assert translation.translate_text("مرحبا", "ar", "ar") == "مرحبا"


def test_empty_text_is_rejected():
    with pytest.raises(ValueError):
        translation.translate_text("  ", "en", "fr")


def test_missing_pair_is_explicit(monkeypatch):
    install_fake_argos(monkeypatch)
    with pytest.raises(translation.LocalTranslationUnavailable):
        translation.translate_text("hello", "fr", "en")


def test_status_is_unavailable_when_no_models_are_installed(monkeypatch):
    from local_engine import api

    monkeypatch.setattr(api, "installed_languages", lambda: [])
    status = api.local_engine_status()
    assert status["available"] is False
    assert status["installed_languages"] == []
    assert "no language packages" in status["reason"].lower()


def test_status_lists_installed_local_models(monkeypatch):
    from local_engine import api

    monkeypatch.setattr(
        api,
        "installed_languages",
        lambda: [translation.LanguageInfo(code="en", name="English")],
    )
    status = api.local_engine_status()
    assert status["available"] is True
    assert status["installed_languages"] == [{"code": "en", "name": "English"}]


def test_local_translate_endpoint_returns_offline_result(monkeypatch):
    from local_engine import api

    monkeypatch.setattr(api, "translate_text", lambda text, source, target: "bonjour")
    result = api.local_translate(api.LocalTranslateRequest(
        text="hello", source="en", target="fr"
    ))
    assert result["translated"] == "bonjour"
    assert result["mode"] == "offline"
    assert result["engine"] == "argos-translate"


def test_local_translate_endpoint_never_falls_back_to_cloud(monkeypatch):
    from fastapi import HTTPException
    from local_engine import api

    def missing_pair(*args):
        raise translation.LocalTranslationUnavailable("pair missing")

    monkeypatch.setattr(api, "translate_text", missing_pair)
    with pytest.raises(HTTPException) as error:
        api.local_translate(api.LocalTranslateRequest(
            text="hello", source="en", target="xx"
        ))
    assert error.value.status_code == 503
