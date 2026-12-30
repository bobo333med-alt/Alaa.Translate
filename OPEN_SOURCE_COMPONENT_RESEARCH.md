# Open-source component research (Android-first offline translator)

Research date: 2026-12-30

This document records candidates inspected for the Alaa.Translate local-engine lab. A repository being open source does not automatically make every model weight, voice, or bundled dataset freely redistributable. Each model artifact must pass a separate license and quality review.

## Recommended architecture

### 1. Android application reference: RTranslator
- Repository: https://github.com/niedev/RTranslator
- Application license shown by GitHub: Apache-2.0.
- Why it matters: a real Android offline conversation translator already implements the two-phone conversation workflow, turn-taking mode, local ASR/translation, and playback. It is the strongest implementation reference found, so we should study its architecture before writing an entire Android app from scratch.
- Important caution: the repository README labels v3.0 as a beta. It describes a choice of Mozilla Bergamot, MADLAD-400 3B, and HY-MT 1.5 1.8B translation models, and FastText/Lingua language identification. Do not treat its claims or models as production-validated without testing.
- Legacy v2 warning: its README identifies the older NLLB model as non-commercial-use only and Whisper for ASR. Do not reuse the legacy NLLB weights for a commercial product unless the exact license permits it.
- Hardware caution: the README says at least 6 GB RAM is needed for its older optimized pipeline to avoid crashes. This is not a universal minimum for our future smaller models; measure on the actual target phone.

### 2. Speech runtime: sherpa-onnx
- Repository: https://github.com/k2-fsa/sherpa-onnx
- Functions documented locally: streaming/non-streaming ASR, TTS, VAD, language identification, and offline machine translation.
- Platforms documented by the project include Android and ARM64, with Kotlin/Java/C/C++ APIs.
- The repository contains Kotlin/Java examples for offline machine translation using an INT4 VoxNexus-MT model. However, the Java example README lists desktop platforms in its tested-platform table. Android packaging and end-to-end MT must therefore be verified separately before we depend on it.
- Use this as the first runtime candidate for native Android ASR/TTS and as a candidate—not yet a confirmed Android integration—for MT.

### 3. Offline translation alternatives
- Argos Translate: https://github.com/argosopentech/argos-translate
  - Python library using installable language-pair packages, with pivot translation through English where direct pairs are absent.
  - Suitable for the current Python development adapter and a self-hosted/local desktop service.
  - Not an Android on-device engine in the current Alaa.Translate branch.
- Bergamot / browser WASM candidate: https://github.com/Quad4-Software/translatasm
  - A community implementation advertises around 60 languages and offline browser translation after model loading.
  - Treat as experimental until repository maintenance, model provenance, mobile performance, and license details are checked.
- LibreTranslate: https://github.com/LibreTranslate/LibreTranslate
  - Self-hostable API powered by Argos Translate; useful for private server mode, but not a substitute for on-device offline translation.

### 4. Speech recognition alternatives
- Vosk Android: https://github.com/alphacep/vosk-android-demo
  - Mature Android integration reference for offline recognition.
  - Model availability and language accuracy vary; benchmark Arabic and Tunisian Arabic before selecting it.
- sherpa-onnx remains the preferred first runtime because one engine can cover ASR, VAD, and TTS, and it also has an MT interface.

### 5. TTS alternatives
- sherpa-onnx TTS models (including Piper-family models) are candidates for local playback.
- HayaiTTS: https://github.com/HayaiApp/HayaiTTS
  - Android offline TTS implementation based on sherpa-onnx; useful as an integration reference.
  - Check the GPL-3.0 application license and the license of every included voice before reuse.
- Android system TTS can be retained as a fallback only if the user explicitly accepts that voice data/engine may be separately installed and may not meet the fully offline/open-source requirement.

## Decisions for Alaa.Translate

1. Keep the existing Python Argos adapter as a testable offline text-translation prototype; do not pretend it is the Android runtime.
2. Build the Android application around native Kotlin/Android first, using sherpa-onnx for speech components after device-specific profiling.
3. Study RTranslator v3's architecture to avoid reinventing conversation transport and offline model management. Reuse code only after checking Apache-2.0 notices, dependencies, and model licenses.
4. Evaluate Bergamot, MADLAD-400, HY-MT, VoxNexus-MT, and Argos by exact language pair, model size, latency, RAM, and license. No language is marked supported merely because a model card lists it.
5. Keep local mode strictly local: no hidden cloud fallback, no Groq/OpenRouter calls, and an explicit error when a local model is missing.
6. Keep the deployed `main` branch and all other user projects untouched until the Android app passes tests on the user's actual device.

## Blocking device validation

Before selecting quantization/model bundles, record the exact Android phone model, RAM variant, chipset, Android version, and free storage. Different variants of the same phone can have different chipsets and memory. Then benchmark:
- cold-start and warm-start time;
- peak RAM and app stability;
- real-time factor for ASR and TTS;
- translation latency and quality for Arabic, French, English, and any additional pair;
- battery/thermal behavior over a 10-minute conversation;
- airplane-mode operation after models are installed.

## Source links
- RTranslator: https://github.com/niedev/RTranslator
- sherpa-onnx: https://github.com/k2-fsa/sherpa-onnx
- sherpa-onnx Java/Kotlin examples: https://github.com/k2-fsa/sherpa-onnx/tree/master/kotlin-api-examples
- Argos Translate: https://github.com/argosopentech/argos-translate
- LibreTranslate: https://github.com/LibreTranslate/LibreTranslate
- Vosk Android demo: https://github.com/alphacep/vosk-android-demo
- HayaiTTS: https://github.com/HayaiApp/HayaiTTS
- translatasm: https://github.com/Quad4-Software/translatasm


## Repository-version verification (important correction)

The repository's default branch README is an older RTranslator 1.x document and describes paid Google Cloud APIs. Do not use that default-branch version as the offline implementation.

The separately inspected `v3.00` branch README explicitly describes on-device/offline translation and speech recognition, and says models are downloaded to the phone. Its v3 beta notes offer Mozilla Bergamot, MADLAD-400 3B, and HY-MT 1.5 1.8B translation choices. The v3 README still warns that the application needs at least 6 GB RAM for stable operation and a sufficiently fast CPU. It lists Android minimum SDK 28 and `arm64-v8a` in the app Gradle configuration. These constraints make it a useful reference and candidate base, but not a guaranteed fit for every Android phone.

The same README's older v2 model inventory identifies NLLB-Distilled-600M as non-commercial-use only. Do not assume the v3 model choices share that license or that the app's Apache code license covers the model weights. Obtain and inspect the exact license/model card for every selected artifact before bundling or distributing it.

Inspected source files:
- https://github.com/niedev/RTranslator/blob/v3.00/README.md
- https://github.com/niedev/RTranslator/blob/v3.00/app/build.gradle
- https://github.com/niedev/RTranslator/blob/v3.00/build.gradle
