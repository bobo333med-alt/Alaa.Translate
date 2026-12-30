# Alaa.Translate — Offline Engine Lab

## Objective
Build an Android-first, genuinely offline speech translation app. Offline inference must never silently fall back to Groq, OpenRouter, or another cloud service.

This work is isolated on `local-engine-lab`. The production `main` branch and Render service have not been changed. Chat-Core TTS 2 and Call Assist are out of scope and have not been touched.

## Implemented

### Python development adapter
- Argos Translate adapter using only language packages already installed locally.
- `/local-engine/status`, `/local-engine/languages`, and `/local-engine/translate`.
- Explicit `503` when a local package or language pair is unavailable; no cloud fallback.
- Optional/lazy Groq loading so local-engine routes can start without a Groq secret.
- Safer temporary audio-file handling and a 20 MB request limit on the legacy transcription route.
- Unit tests: 8 passing.

### Android application
- Native Kotlin app, package `tn.alaa.translate`, minimum Android API 28, ARM64 target.
- sherpa-onnx v1.13.5 native runtime included in the APK; CI verifies the ARM64 libraries.
- Microphone PCM16 capture and local Omnilingual ASR CTC v2 INT8 inference.
- User-initiated ASR model download with SHA-256 verification and safe archive extraction.
- Bergamot/Marian translation engine integrated through the pinned translate-kit Android JNI module.
- Four user-initiated Mozilla translation model downloads are pinned by SHA-256 and verified in CI:
  - Arabic → English
  - English → Arabic
  - French → English
  - English → French
- Arabic ↔ French is handled through the English pivot.
- Offline source-language detection for Arabic, English, and French.
- Recognized speech can be sent directly to the local translation path; typed text is also supported.
- Translation inference is local after model installation. Model downloads require an internet connection once.
- Translation model files total approximately 146.6 MB after decompression. Install the ASR model first; its installer requires 700 MB free during extraction, then the translation installer requires 250 MB free.

## Verification completed
- Python local-engine tests: 8 passed.
- Mozilla translation model assets: all four model weights downloaded, decompressed, and matched their pinned SHA-256 values; vocabulary and shortlist archives passed integrity checks.
- ASR model archive SHA-256 and extraction checks passed in CI.
- An earlier Android APK build succeeded and verified the presence of both the sherpa-onnx and Bergamot native runtimes.
- Android source-language detection and speech-to-translation integration compile in the current build pipeline; the latest license-inclusive APK verification is in progress.
- TTS model assets have been downloaded and hashed in CI for research/selection; they are not yet installed or used by the app.

## Licensing
- The sherpa-onnx v1.13.5 Android JNI binary contains eSpeak-NG phonemization code under GPL-3.0-only.
- Therefore the Android app source is licensed under GPL-3.0-only; see `android/LICENSE`. Commercial distribution is possible, but recipients must receive the corresponding source under GPL-3.0. A closed-source distribution would require replacing/rebuilding this component.
- Mozilla Bergamot model weights are MPL-2.0.
- The ASR model and Nabra Arabic TTS candidate are Apache-2.0.
- The selected Piper French UPMC voice is CC BY-SA 4.0; the selected Piper English LibriTTS-R voice is CC BY 4.0.
- Full notices and upstream attributions are in `THIRD_PARTY_NOTICES.md` and the APK assets.

## Not yet implemented or verified
- TTS model installation and playback in the Android app.
- Complete ASR → MT → TTS speech interpreter pipeline.
- Tunisian dialect ASR and TTS quality; current Arabic support must not be advertised as proven Tunisian dialect support.
- Physical-device testing of ASR speed, translation quality, TTS quality, RAM, storage, battery, and offline behavior.
- Long-session stability, audio interruption handling, and low-latency streaming/VAD.

## Architecture target
1. Android audio capture with explicit user control.
2. On-device ASR through sherpa-onnx.
3. On-device translation through Bergamot/Marian.
4. On-device TTS through separately licensed voices.
5. No cloud fallback in Offline mode. Missing models produce a clear unavailable message.
6. Model installation is explicit, hash-verified, and separate from inference.

## Acceptance gates
1. No cloud API calls in the offline inference path.
2. Missing language packages/models produce an explicit unavailable response.
3. Each language pair is tested with a reviewed sentence set and human review.
4. ASR and TTS are tested with Arabic, French, and English samples; Tunisian dialect quality is measured separately.
5. Measure latency, RAM, storage, package size, and battery on the actual Android device.
6. Keep authentication, Firebase, messaging, and call features out of this lab until the offline core is stable.
7. Do not claim full completion or merge to production until physical-device end-to-end acceptance tests pass.

## Reference build
- The upstream RTranslator v3.00 reference build workflow is manual-only.
- Any artifact from that workflow is an upstream reference app, not Alaa.Translate.
- No RTranslator application code is represented as integrated into Alaa.Translate.
