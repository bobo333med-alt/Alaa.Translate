package tn.alaa.translate

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineOmnilingualAsrCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** On-device ASR only. This class has no network code or cloud fallback. */
class OfflineAsrEngine(private val modelDirectory: File) {
    fun transcribePcm16Mono(pcm16LittleEndian: ByteArray, sampleRate: Int = 16_000): String {
        require(sampleRate == 16_000) { "يجب أن يكون الصوت 16 kHz" }
        require(pcm16LittleEndian.size >= 8_000) { "التسجيل قصير جداً" }
        require(pcm16LittleEndian.size % 2 == 0) { "بيانات الصوت غير مكتملة" }

        val model = File(modelDirectory, "model.int8.onnx")
        val tokens = File(modelDirectory, "tokens.txt")
        check(model.isFile && tokens.isFile) { "نموذج التعرف غير مثبت" }

        val shorts = ByteBuffer.wrap(pcm16LittleEndian)
            .order(ByteOrder.LITTLE_ENDIAN)
        val samples = FloatArray(pcm16LittleEndian.size / 2) {
            shorts.short.toFloat() / 32768.0f
        }

        val modelConfig = OfflineModelConfig(
            omnilingual = OfflineOmnilingualAsrCtcModelConfig(
                model = model.absolutePath
            ),
            tokens = tokens.absolutePath,
            numThreads = 2,
            provider = "cpu"
        )
        val recognizer = OfflineRecognizer(
            config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = sampleRate, featureDim = 80),
                modelConfig = modelConfig
            )
        )
        val stream = recognizer.createStream()
        return try {
            stream.acceptWaveform(samples, sampleRate)
            recognizer.decode(stream)
            recognizer.getResult(stream).text.trim()
        } finally {
            stream.release()
            recognizer.release()
        }
    }
}
