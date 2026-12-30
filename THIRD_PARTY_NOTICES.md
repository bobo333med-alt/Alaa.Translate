# Third-party components and model notices

This file records the components selected for the experimental Android build. It is not a substitute for the full license texts shipped by each upstream project.

## Android speech recognition

- **eSpeak-NG** — GNU General Public License v3.0 only. The pinned sherpa-onnx Android JNI binary contains eSpeak-NG phonemization code. Source: https://github.com/csukuangfj/espeak-ng/tree/ed530aa113046142eb5115cf2fc9157854d0ffe1
- Because this GPL-3.0-only component is linked into the Android runtime, the Android application source is licensed under GPL-3.0-only (`android/LICENSE`). Commercial distribution is permitted, but recipients must receive the corresponding source under GPL-3.0. A closed-source distribution would require replacing/rebuilding this component.

- **sherpa-onnx** — Apache License 2.0, pinned Android AAR `v1.13.5`. Source: https://github.com/k2-fsa/sherpa-onnx/tree/v1.13.5
- **Omnilingual ASR CTC v2 300M int8 ONNX model** — Meta Platforms, Inc. and affiliates; Apache License 2.0. The ONNX export/quantization is distributed by the sherpa-onnx project. The downloaded archive includes its own `LICENSE` file.
- Pinned archive: `sherpa-onnx-omnilingual-asr-1600-languages-300M-ctc-v2-int8-2026-02-05.tar.bz2`
- SHA-256: `951b32409aade32bd525310bb39e9666773ba3fc611a39e817f620936d76c631`
- Source: https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models

## Android text translation

- **translate-kit** — Apache License 2.0. It provides the Android JNI/Kotlin bridge and C ABI wrapper. Source is pinned as a Git submodule at `android/third_party/translate-kit`.
- **Mozilla Bergamot inference engine** — Mozilla Public License 2.0.
- **Marian NMT** — MIT License.
- Other statically linked dependencies (SentencePiece, ssplit-cpp, PCRE2, intgemm, ruy, CLD2, and related components) retain their upstream licenses.
- The full component inventory and attribution are maintained in the pinned upstream files:
  - `android/third_party/translate-kit/NOTICE`
  - `android/third_party/translate-kit/THIRD_PARTY_LICENSES.md`
- **Mozilla Firefox translation model weights** used for Arabic↔English and French↔English are distributed under MPL-2.0 by Mozilla. Model files are downloaded separately after the user's explicit action; they are not bundled in the APK.
- Official model registry: https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json
- Mozilla model documentation: https://github.com/mozilla/translations

## Offline speech synthesis models

- **Nabra-82M Arabic MSA TTS** — Apache License 2.0; single MSA voice `af_msa`, speaker 0, 24 kHz; uses the sherpa-onnx Kokoro runtime. Model files are downloaded individually and SHA-256 verified. Source: https://huggingface.co/marwanelamami/nabra-82m-sherpa-onnx
- **Piper French `fr_FR-upmc-medium-int8`** — CC BY-SA 4.0; two speakers, medium quality, 22.05 kHz. The archive model card is retained with the installed model. Dataset source: https://github.com/marytts/upmc-pierre-data
- **Piper English `en_US-libritts_r-medium-int8`** — CC BY 4.0. The archive model card is retained with the installed model.
- The French archive includes the eSpeak-NG data directory used by all three voices. eSpeak-NG is GPL-3.0-only and its full license is bundled with the app.
- The three voices are downloaded after the user explicitly taps the install button; no model weights are bundled in the APK.



## Distribution notes

- Keep the upstream `NOTICE`, `LICENSE`, and third-party license inventory with any release containing the native translation library.
- Keep the model's own license notice beside installed model files.
- Model downloads are optional and explicit. Once installed, speech recognition and translation inference run locally; no text or audio is sent to a translation server.
- The project must not claim that every language or dialect is supported until it passes on-device quality testing.
