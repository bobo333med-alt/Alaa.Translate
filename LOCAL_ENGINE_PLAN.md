# Alaa-Translate — Offline Engine Lab

## Objective
Build an independently testable, open-source, Android-first offline speech
translation engine. This branch is isolated from the deployed `main` branch.

## Implemented in this branch
- Argos Translate adapter that uses only language packages already installed
  locally. It never calls Groq, OpenRouter, or another cloud translation API.
- `/local-engine/status`, `/local-engine/languages`, and
  `/local-engine/translate` API routes.
- Explicit `503` when a local model or language pair is unavailable; there is
  no silent cloud fallback.
- Optional/lazy Groq loading so the local-engine API can start without a Groq
  secret. Legacy Groq routes remain separate.
- Safer temporary audio-file handling and a 20 MB request limit on the legacy
  cloud transcription route.
- Unit tests and a GitHub Actions workflow definition.

## Verified technical direction
- `sherpa-onnx` provides local ASR and TTS runtimes and supports Android and
  Kotlin/Java. Its official Flutter/Dart package also exposes offline ASR and
  TTS, but the currently documented Dart API does not expose offline machine
  translation.
- The sherpa-onnx project documents an offline machine-translation C API and a
  Java example using the INT4 VoxNexus-MT model. Before adopting this on Android,
  verify the Android native library/API packaging and supported language pairs.
- Argos remains a candidate for offline text translation where a supported
  package exists. The current Python adapter is a development/test adapter, not
  yet an on-device Android runtime.
- Every acoustic model, translation model, and voice must have its own license
  and model-card review. An open-source runtime does not automatically make all
  model weights open or commercially reusable.

## Android implementation status
- Native Kotlin Android application and CI-built debug APK are present on this branch.
- sherpa-onnx v1.13.5 ARM64 native runtime is packaged and verified in the APK.
- A user-initiated, SHA-256-pinned installer for Omnilingual ASR CTC v2 INT8 is implemented.
- Microphone PCM16 capture and local OfflineRecognizer inference are wired in the app.
- These Android ASR components compile and package in CI, but have not yet been tested on a physical phone.

## Not yet implemented
- On-device machine translation wired into the Android app.
- On-device TTS voice installation and synthesis.
- A continuous low-latency ASR → MT → TTS interpreter pipeline.
- Device performance, battery, memory, offline, and language-quality acceptance tests.

## Architecture target
1. Android audio capture and voice activity detection.
2. On-device ASR through sherpa-onnx.
3. On-device translation through a verified sherpa-onnx MT model or another
   compatible open model; Argos is retained as a development alternative.
4. On-device TTS through a separately licensed sherpa-onnx voice.
5. No cloud fallback in Offline mode. If a model is missing, show a clear
   unavailable message rather than sending audio or text to a remote API.

## Acceptance gates
1. No cloud API calls in the local-engine path.
2. Missing language packages/models produce an explicit unavailable response.
3. Each language pair is tested with a reviewed sentence set and human review.
4. Measure latency, RAM, package size, and battery use on the actual Android
   device before claiming practical offline support.
5. Keep existing authentication, Firebase, messaging, and call routes intact.
6. Do not merge or deploy this lab branch to production until the above gates pass.

## Current development setup
Install optional Argos dependency:
```bash
pip install -r requirements-local.txt
```
Install an Argos language pair only on the machine that will host the Python
adapter, using `tools/install_argos_pair.py`. No package is downloaded by an API
request.


## Android reference build (added)
- A GitHub Actions workflow now checks out the upstream RTranslator `v3.00`
  offline Android source (including submodules) and attempts a debug APK build.
- If the build succeeds, it uploads a 14-day GitHub Actions artifact named
  `rtranslator-v3-reference-debug-apk`.
- This artifact is an upstream reference application, **not** an Alaa.Translate
  branded or integrated app. It is intended only to validate the Android toolchain
  and provide an immediately testable offline reference.
- The workflow targets the upstream project's own Gradle/Android configuration;
  no upstream application code is copied into or represented as Alaa.Translate.
- The Alaa.Translate native Android implementation remains incomplete until its
  own package identity, interface, model/runtime integration, and end-to-end
  offline acceptance tests are implemented.
