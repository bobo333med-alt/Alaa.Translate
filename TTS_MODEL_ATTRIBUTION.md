# Offline TTS model attribution and licenses

Alaa.Translate downloads these optional models only after the user selects **تنزيل أصوات النطق الثلاثة**. The models are stored on the device and inference/playback is local.

## Arabic — Nabra-82M

- Language: Modern Standard Arabic (MSA), not Tunisian dialect.
- Voice: `af_msa`, speaker ID 0, 24 kHz.
- License: Apache-2.0.
- Source and model card: https://huggingface.co/marwanelamami/nabra-82m-sherpa-onnx
- Files: `model.int8.onnx`, `tokens.txt`, `voices.bin`.
- SHA-256:
  - model.int8.onnx: `c7d97415185e473be829a35d8db1c33f5a93a8dca2469c27d1a79afc97379aad`
  - tokens.txt: `edfe98c9dd03d52ed8bd8d3cd906e32983cccd4e53b3ebc38f0bd4911276549d`
  - voices.bin: `129d447a7c9bdce1d5b6cb5ecb789bbfd9f427b7775131a97dfa5638583b3b92`

## French — Piper UPMC medium

- Language: French (France), two speakers, medium quality, 22.05 kHz.
- Dataset source: https://github.com/marytts/upmc-pierre-data
- Model card license: Creative Commons Attribution-ShareAlike 4.0 (CC BY-SA 4.0).
- Official license: https://creativecommons.org/licenses/by-sa/4.0/
- Model archive: `vits-piper-fr_FR-upmc-medium-int8.tar.bz2`
- Archive SHA-256: `ec4930dd3778e19e6ea2bc0d16c5a50a82f428ba7ee43dceab1df7efbaf9f1d3`
- The model card is retained in the installed model directory.

## English — Piper LibriTTS-R medium

- Language: English (United States).
- Model card license: Creative Commons Attribution 4.0 (CC BY 4.0).
- Official license: https://creativecommons.org/licenses/by/4.0/
- Model archive: `vits-piper-en_US-libritts_r-medium-int8.tar.bz2`
- Archive SHA-256: `7e4552e239988f4896872822b56e99e0e9e00958164e3f6bdf5ee14391fbe829`
- The model card is retained in the installed model directory.

## Shared phonemizer data

- eSpeak-NG data is included in the French model archive and installed for the three TTS voices.
- eSpeak-NG license: GNU GPL-3.0-only; full license text is included in the APK under `assets/licenses/espeak-ng-GPL-3.0.txt`.
- eSpeak-NG source: https://github.com/csukuangfj/espeak-ng/tree/ed530aa113046142eb5115cf2fc9157854d0ffe1

These notices do not imply that voice quality or pronunciation has been validated on every Android device. The Arabic voice is MSA; Tunisian Arabic speech synthesis is not claimed.
