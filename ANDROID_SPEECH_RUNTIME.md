# Android speech runtime integration

## Current branch state

- The Android app now declares sherpa-onnx Android runtime `com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v1.13.5`.
- JitPack is configured in Gradle dependency resolution.
- The dependency is the native runtime foundation for on-device speech recognition (ASR) and speech synthesis (TTS).
- No acoustic model or voice is bundled or downloaded by the app yet.
- No microphone capture, ASR inference, TTS inference, or translation inference is claimed to work yet.

## Why this runtime

The official sherpa documentation provides Android demos that resolve this dependency through JitPack. It also requires model files to be supplied separately in the app assets or installed on device. This separation is intentional: model weights have independent size, language coverage, quality, and license constraints.

Official Android integration guide:
https://k2-fsa.github.io/sherpa/onnx/java-api/android.html

Official Android build and model guidance:
https://github.com/k2-fsa/sherpa/blob/master/docs/source/onnx/android/build-sherpa-onnx.rst

## Integration sequence

1. Verify that the Android app resolves and packages the sherpa-onnx runtime for the supported Android ABI.
2. Add a model catalog with explicit language, model version, file size, SHA-256, and license metadata.
3. Select and license-review an Arabic-capable ASR model and an appropriate TTS voice; benchmark them on the target phone before enabling them.
4. Implement model installation with checksum verification and atomic activation.
5. Wire microphone capture to sherpa ASR and local TTS playback; ensure Offline mode has no network fallback.
6. Add an Android MT runtime only after a concrete model/API combination is verified on Android. The desktop Kotlin MT example alone is not sufficient evidence of Android support.

## Non-negotiable safety and product rules

- Never label a language or pair as supported until it passes device tests.
- Missing or corrupt models must produce an explicit local-unavailable message.
- Offline mode must not make network requests.
- Keep all work on `local-engine-lab`; do not deploy or merge into production until acceptance tests pass.
