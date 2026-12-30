# Android speech runtime integration

## Implemented on `local-engine-lab`

- Android app includes sherpa-onnx runtime `v1.13.5`; CI verifies the ARM64 native libraries and Kotlin classes are inside the APK.
- The app has a user-initiated installer for the official sherpa-onnx Omnilingual ASR 300M CTC v2 INT8 package.
- The archive is downloaded only after the user taps the download button. Its pinned SHA-256 is checked before extraction:
  `951b32409aade32bd525310bb39e9666773ba3fc611a39e817f620936d76c631`.
- The installer extracts only `model.int8.onnx`, `tokens.txt`, and `LICENSE`; it rejects links/path traversal, checks file sizes, stages the installation, and activates it only when all required files are present.
- The app checks for at least 700 MB free storage before downloading.
- The app captures microphone audio as mono PCM16 at 16 kHz, with a 30-second cap, and passes it to the local sherpa `OfflineRecognizer` Omnilingual CTC API.
- ASR inference has no network code or cloud fallback. Once the model is installed, recognition runs locally.
- The microphone permission is requested only when the user starts recording.
- CI verifies the APK contains the expected permissions and that the Android source has no other hard-coded HTTPS endpoint beyond the pinned model archive.

## ASR model selection and license

Selected first candidate:
- Model: `sherpa-onnx-omnilingual-asr-1600-languages-300M-ctc-v2-int8-2026-02-05`
- Official archive: https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-omnilingual-asr-1600-languages-300M-ctc-v2-int8-2026-02-05.tar.bz2
- Archive size: 292,313,120 bytes (about 279 MiB); the ONNX model is about 348 MiB after extraction.
- Model license file identifies Meta Platforms, Inc. and Apache License 2.0.
- sherpa-onnx v1.13.5 Kotlin API contains `OfflineOmnilingualAsrCtcModelConfig` and `OfflineRecognizer` support for this model (model config type 44).
- The upstream model documentation lists support for 1,600+ languages. This is not a guarantee of Tunisian dialect accuracy or adequate speed on every phone. Arabic and Tunisian Arabic need separate human-reviewed tests on the target device.

The download permission is limited in product behavior to the explicit model-install action; it does not mean that transcription or translation requires a network connection. The app does not send recordings to any server.

## Still incomplete

- This ASR path is a first working integration candidate, not yet verified on a physical phone. A GitHub APK build proves compilation and packaging only.
- Local text translation is integrated using four Mozilla Bergamot pairs: Arabic↔English and French↔English. Arabic↔French uses an English pivot. This is a prototype limited to Arabic, English, and French.
- Local TTS engines are integrated for Arabic MSA (Nabra/Kokoro), French (Piper UPMC VITS), and English (Piper LibriTTS-R VITS). The user must explicitly download the voice files; their SHA-256 checksums are pinned in `OfflineTtsInstaller.kt`.
- The TTS playback path uses sherpa-onnx `OfflineTts` and Android `AudioTrack`. It has not yet passed a real-device inference/playback test.
- No streaming, live two-way interpreter pipeline is implemented yet.
- Battery, latency, peak RAM, heat, and recognition quality have not yet been measured on the user's actual Android device.

## Next engineering gates

1. Pass Android CI and inspect the APK verification output.
2. Install on a physical ARM64 phone and download the model over a stable Wi-Fi connection.
3. Test Arabic MSA, Tunisian Arabic, French, and English sample recordings, and record WER/qualitative error notes.
4. Measure model load time, inference real-time factor, RAM, battery, and thermal behavior.
5. Test local text translation quality for Arabic, French, and English, including the Arabic↔French pivot path.
6. Install the three TTS voices on a physical phone and test Arabic MSA, French, and English playback; measure RAM, latency, and audio quality.
7. Keep inference local after model installation. No Groq/OpenRouter fallback is allowed.

## Official references

- sherpa-onnx Android Java/Kotlin API: https://k2-fsa.github.io/sherpa/onnx/java-api/android.html
- sherpa-onnx v1.13.5 OfflineRecognizer Kotlin source: https://github.com/k2-fsa/sherpa-onnx/blob/v1.13.5/sherpa-onnx/kotlin-api/OfflineRecognizer.kt
- Omnilingual ASR model documentation: https://k2-fsa.github.io/sherpa/onnx/omnilingual-asr/models.html
- Apache License 2.0: https://www.apache.org/licenses/LICENSE-2.0
