package tn.alaa.translate

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File

/** On-device speech synthesis and playback. This class contains no network code. */
class OfflineTtsEngine(private val installer: OfflineTtsInstaller) {
    fun speak(text: String, language: String) {
        require(text.isNotBlank()) { "لا يوجد نص لنطقه" }
        require(text.length <= 2_000) { "النص طويل جداً للنطق في هذه النسخة" }
        require(language in setOf("ar", "fr", "en")) { "لغة النطق غير مدعومة" }
        check(installer.isInstalled(language)) { "صوت اللغة غير مثبت" }

        val directory = installer.languageDirectory(language)
        val espeak = installer.espeakDirectory().absolutePath
        val modelConfig = when (language) {
            "ar" -> OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = File(directory, "model.int8.onnx").absolutePath,
                    voices = File(directory, "voices.bin").absolutePath,
                    tokens = File(directory, "tokens.txt").absolutePath,
                    dataDir = espeak,
                    lang = "ar"
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu"
            )
            "fr" -> OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = File(directory, "fr_FR-upmc-medium.onnx").absolutePath,
                    tokens = File(directory, "tokens.txt").absolutePath,
                    dataDir = espeak
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu"
            )
            else -> OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = File(directory, "en_US-libritts_r-medium.onnx").absolutePath,
                    tokens = File(directory, "tokens.txt").absolutePath,
                    dataDir = espeak
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu"
            )
        }

        val tts = OfflineTts(
            config = OfflineTtsConfig(
                model = modelConfig,
                maxNumSentences = 2
            )
        )
        try {
            val generated = tts.generate(text, sid = 0, speed = 1.0f)
            playPcm(generated.samples, generated.sampleRate)
        } finally {
            tts.release()
        }
    }

    private fun playPcm(samples: FloatArray, sampleRate: Int) {
        require(samples.isNotEmpty() && sampleRate in 8_000..48_000) {
            "لم ينتج محرك النطق صوتاً صالحاً"
        }
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        check(minBuffer > 0) { "تنسيق الصوت غير مدعوم على هذا الهاتف" }
        val track = AudioTrack(
            AudioManager.STREAM_MUSIC,
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer, 8_192),
            AudioTrack.MODE_STREAM
        )
        try {
            check(track.state == AudioTrack.STATE_INITIALIZED) { "تعذر تهيئة مشغل الصوت" }
            track.play()
            val shorts = ShortArray(2_048)
            var offset = 0
            while (offset < samples.size) {
                val count = minOf(shorts.size, samples.size - offset)
                for (i in 0 until count) {
                    val value = (samples[offset + i].coerceIn(-1.0f, 1.0f) * 32767.0f).toInt()
                    shorts[i] = value.toShort()
                }
                val written = track.write(shorts, 0, count)
                check(written > 0) { "انقطع تشغيل الصوت" }
                offset += written
            }
            while (track.playbackHeadPosition.toLong() < samples.size.toLong()) {
                if (Thread.currentThread().isInterrupted) break
                Thread.sleep(20)
            }
        } finally {
            try { track.pause() } catch (_: Exception) { }
            try { track.flush() } catch (_: Exception) { }
            track.release()
        }
    }
}
