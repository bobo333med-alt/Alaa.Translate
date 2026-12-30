# Android offline machine-translation research

Research snapshot: 2026-12-30

## Strongest current candidate: Mozilla Firefox Translations / Bergamot

The current Mozilla Translations project publishes an Apache/MPL-compatible local Marian-based inference engine and model registry. The project README says the model files are distributed under MPL-2.0 and are compatible with bergamot-translator:
- Project: https://github.com/mozilla/translations
- Current model registry: https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json
- Engine code: https://github.com/mozilla/translations/tree/main/inference
- Model registry UI: https://mozilla.github.io/translations/model-registry/

The current registry snapshot generated on 2026-12-30 includes these released model directions:
- Arabic → English (`ar-en`), base-memory, 31,561,787 uncompressed model bytes, Flores200-plus BLEU 38.8531.
- English → Arabic (`en-ar`), base-memory, 31,561,787 uncompressed model bytes, BLEU 29.359.
- French → English (`fr-en`), base-memory, 31,561,787 uncompressed model bytes, BLEU 42.9512.
- English → French (`en-fr`), base-memory, 31,561,787 uncompressed model bytes, BLEU 48.8533.

There is no direct Arabic ↔ French pair in this registry snapshot. The Firefox Translations architecture supports English pivoting, so Arabic ↔ French can be evaluated as two stages:
- Arabic → English → French
- French → English → Arabic

This is a candidate architecture, not a claim of production quality. Two-stage pivoting can compound errors. Tunisian Arabic is not the same as Modern Standard Arabic; quality must be tested with Tunisian speech transcripts and real user sentences.

## Why this is preferable to the current sherpa MT option

- sherpa-onnx exposes offline MT, but its current backend is VoxNexus-MT and the associated model weights have separate VoxNexus/Gemma license conditions. Do not adopt it for a commercial product without satisfying those conditions.
- OPUS-MT has Apache-2.0 Arabic/French checkpoints, but the inspected French-to-Arabic model card reports a low Tatoeba BLEU score (14.4), so it is not the first choice without better validation.
- Mozilla's released models are much smaller than large LLM translation models and have explicit model metrics and an MPL-2.0 model distribution statement.

## Android integration status and blockers

- The old `mozilla/translate` demonstration repository is archived/deprecated. It contains a 5.2 MB WebAssembly engine artifact and a browser worker, but its worker uses an old model registry schema and an old model source. Do not copy it unchanged into Alaa.Translate.
- The current `mozilla/translations` repository contains the maintained inference engine source, but no prebuilt WASM artifact in its repository tree snapshot. The Android integration must therefore either:
  1. build and package a compatible Bergamot WebAssembly runtime and run it in a local Android WebView, or
  2. build the native Marian/Bergamot engine for Android and expose it through JNI.
- Prefer the WebView/WASM proof of concept first if the maintained engine can be built reproducibly and the Android WebView can run it fully offline. If not, investigate native ARM64 packaging.
- Model files should be downloaded only after a user action, verified against SHA-256 values from the official registry, and stored locally. Translation must not make network requests after model installation.
- Do not use a free CORS proxy or any third-party model mirror. The archived demo's proxy is explicitly marked as potentially insecure and is not suitable for this app.

## Next acceptance tests

1. Build the maintained Bergamot engine for a reproducible WebAssembly target, or prove the archived artifact is binary-compatible before using it for a prototype.
2. Package the engine inside the APK; no runtime engine fetch.
3. Install four released model directions and their vocabulary/shortlist assets from the official registry with integrity verification.
4. Verify Arabic ↔ English and French ↔ English on airplane mode after installation.
5. Evaluate Arabic ↔ French through English using human-reviewed Tunisian Arabic, Modern Standard Arabic, and French sentence sets.
6. Measure APK size, model storage, initialization time, latency, peak RAM, and thermal behavior on a physical Android phone.
7. Do not mark any translation direction as supported until it passes the tests.

## Sources inspected

- Mozilla Translations README and model-license statement: https://github.com/mozilla/translations
- Current registry JSON generated 2026-12-30: https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json
- Archived web demo and its warning: https://github.com/mozilla/translate
- sherpa-onnx offline MT API and VoxNexus backend/license caution: https://k2-fsa.github.io/sherpa/onnx/c-api/html/machine_translation.html
- OPUS-MT Arabic/French model cards: https://huggingface.co/Helsinki-NLP/opus-mt-ar-fr and https://huggingface.co/Helsinki-NLP/opus-mt-fr-ar
