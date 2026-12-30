# Offline TTS integration

## Current Android implementation

- OfflineTtsInstaller downloads model files only after the user presses the TTS download button.
- All downloads use HTTPS, pinned SHA-256 values, bounded sizes, staging directories, and safe TAR extraction.
- The French UPMC archive provides the shared eSpeak-NG data directory. The installer keeps the French MODEL_CARD and English MODEL_CARD beside the installed voice files.
- Arabic uses Nabra-82M with sherpa-onnx Kokoro; French uses Piper UPMC VITS; English uses Piper LibriTTS-R VITS.
- OfflineTtsEngine synthesizes text locally and streams PCM to Android AudioTrack.
- The "استمع إلى الترجمة" button reads the translated output using the selected target language.
- Inference code has no network client. Network is used only by explicit model download actions.

## Model sizes

Approximate installed model sizes:
- Arabic Nabra-82M INT8: 83.2 MB plus tokens and speaker embeddings.
- French UPMC medium INT8: 22.0 MB plus shared eSpeak-NG data.
- English LibriTTS-R medium INT8: 22.5 MB.
- Total installed size: approximately 145–146 MB.

The installer requires 250 MB free to allow safe downloads and staging. The TTS model files are not bundled in the APK.

## Language limitations

- Arabic voice is Modern Standard Arabic (MSA), not Tunisian dialect.
- French voice is French (France).
- English voice is US English.
- These model selections are engineering candidates. Quality, latency, and peak RAM must still be measured on a physical Android phone.

## Validation

- Model archives and individual Arabic model files have pinned SHA-256 values in OfflineTtsInstaller.kt.
- CI downloads the exact assets and runs sherpa-onnx 1.13.5 CPU synthesis tests for all three languages.
- Android CI verifies the app's TTS Kotlin class and native TTS symbols are packaged, and verifies attribution/license assets.
- A successful CI build does not prove that audio playback works on the user's phone; the final acceptance step is a real-device test.
