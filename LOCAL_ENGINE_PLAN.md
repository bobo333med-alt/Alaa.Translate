# Alaa-Translate — Offline Engine Lab

## Objective
Build an independently testable, open-source, offline-first speech translation
engine. This branch is isolated from the deployed `main` branch.

## Current implementation in this branch
- Adds an Argos Translate adapter that uses **only language packages already
  installed locally**. It does not call Groq, OpenRouter, or any cloud translation
  endpoint.
- Adds `/local-engine/status`, `/local-engine/languages`, and
  `/local-engine/translate` API routes.
- Keeps the Argos dependency in `requirements-local.txt`, not the production
  requirements, so the existing Render deployment is unchanged.

## Important limitation
This is the first engine slice, not yet a complete offline speech translator.
Speech recognition (ASR), speech synthesis (TTS), Android packaging, and language
model packaging still need to be implemented and tested. The Render Free service
is not an appropriate target for hosting large on-device speech models.

## Proposed stack (license and model-card review required before shipping)
- Translation: Argos Translate language packages where a suitable pair exists.
- Speech recognition: sherpa-onnx or whisper.cpp Android runtime.
- Speech synthesis: sherpa-onnx-compatible open voices; verify each voice/model
  license independently.
- Android delivery: installable PWA as an early test shell, then a native Android
  wrapper/runtime if browser constraints prevent reliable offline audio inference.

## Acceptance gates
1. No cloud API calls in local-engine code.
2. Missing language packages produce a clear 503 response, never a silent cloud
   fallback.
3. Each language pair is tested with a reviewed sentence set and native-speaker
   checks where possible.
4. Measure latency, memory, package size, and battery use on the actual Android
   device before claiming practical offline support.
5. Keep existing authentication, Firebase, messaging, and call routes intact.

## Local development
Install optional dependency:
```bash
pip install -r requirements-local.txt
```
Install the required Argos language packages using the official Argos package
index/tooling, then start the FastAPI app normally. No package is downloaded by
an API request.
