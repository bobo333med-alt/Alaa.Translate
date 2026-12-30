package tn.alaa.translate

import android.content.Context
import android.os.StatFs
import io.github.marcosholgado.translatekit.ModelSpec
import io.github.marcosholgado.translatekit.TranslateKit
import io.github.marcosholgado.translatekit.TranslationModel
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Installs Mozilla/Bergamot model files. Network is used only here, after an
 * explicit user action; the inference engine itself has no network code.
 */
class MozillaTranslationInstaller(private val context: Context) {
    companion object {
        private const val BASE_URL =
            "https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/"
        private const val MAX_COMPRESSED_BYTES = 64L * 1024L * 1024L
        private const val MAX_UNCOMPRESSED_BYTES = 64L * 1024L * 1024L

        private data class PairSpec(
            val pair: String,
            val directory: String,
            val modelBytes: Long,
            val modelSha256: String,
        )

        private val PAIRS = listOf(
            PairSpec(
                "ar-en",
                "models/ar-en/retrain_base-memory_X9fDxFreTOCslPKzb1CXTg/exported",
                31_561_787L,
                "7b7af0282dc5f4d8805b9a298c2fa828967e3f09ca10f1942ebeea0b2cfc12fa"
            ),
            PairSpec(
                "en-ar",
                "models/en-ar/retrain_base-memory_G3CmhwG_TZext3cys-udHg/exported",
                31_561_787L,
                "ae659d7045fc2e5d6ba50583586a5d94ee4358d92c019847e37b57a0e627faa8"
            ),
            PairSpec(
                "fr-en",
                "models/fr-en/retrain_hr_EFgIftH_RrCyzl5gjemVNg/exported",
                31_561_787L,
                "15f997bc0d13808b0b0fbd0786e684a3c8a52adcd8071844b76123fdacbf2b90"
            ),
            PairSpec(
                "en-fr",
                "models/en-fr/retrain_hr_NLIxDbE1TBGyOTI-zwZagw/exported",
                31_561_787L,
                "6322e296d4fecfe395a8d5723da4ec37ecbe6d7613bb1dfcf4b28e2a47498b68"
            )
        )
    }

    private val root = File(context.filesDir, "models/bergamot")
    private val verifiedPairs = mutableSetOf<String>()

    fun pairDirectory(pair: String): File = File(root, pair)

    fun isInstalledAll(): Boolean = PAIRS.all { isPairInstalled(it.pair) }

    @Synchronized
    fun isPairInstalled(pair: String): Boolean {
        if (pair in verifiedPairs) return true
        val spec = PAIRS.firstOrNull { it.pair == pair } ?: return false
        val dir = pairDirectory(pair)
        val suffix = pair.replace("-", "")
        val model = File(dir, "model.$suffix.intgemm.alphas.bin")
        val vocab = File(dir, "vocab.$suffix.spm")
        val shortlist = File(dir, "lex.50.50.$suffix.s2t.bin")
        val valid = model.isFile && model.length() == spec.modelBytes &&
            sha256(model) == spec.modelSha256 &&
            vocab.isFile && vocab.length() > 1_000L &&
            shortlist.isFile && shortlist.length() > 1_000L
        if (valid) verifiedPairs.add(pair)
        return valid
    }

    fun installAll(onProgress: (String, Long, Long) -> Unit): Int {
        val available = StatFs(context.filesDir.path).availableBytes
        require(available >= 250L * 1024L * 1024L) {
            "يلزم توفير 250 MB على الأقل لتثبيت نماذج الترجمة"
        }
        if (!root.exists() && !root.mkdirs()) error("تعذر إنشاء مجلد نماذج الترجمة")

        var completed = 0
        for (spec in PAIRS) {
            if (!isPairInstalled(spec.pair)) {
                installPair(spec, onProgress)
            }
            completed++
        }
        return completed
    }

    private fun installPair(
        spec: PairSpec,
        onProgress: (String, Long, Long) -> Unit
    ) {
        val suffix = spec.pair.replace("-", "")
        val staging = File(root, "${spec.pair}.installing")
        staging.deleteRecursively()
        if (!staging.mkdirs()) error("تعذر إنشاء مجلد مؤقت للنموذج ${spec.pair}")

        try {
            val files = listOf(
                Triple("model.$suffix.intgemm.alphas.bin.gz", "model.$suffix.intgemm.alphas.bin", true),
                Triple("vocab.$suffix.spm.gz", "vocab.$suffix.spm", false),
                Triple("lex.50.50.$suffix.s2t.bin.gz", "lex.50.50.$suffix.s2t.bin", false)
            )
            for ((remoteName, localName, isModel) in files) {
                val url = "$BASE_URL${spec.directory}/$remoteName"
                downloadAndDecompress(url, File(staging, localName), spec, isModel, onProgress)
            }

            val stagedModel = File(staging, "model.$suffix.intgemm.alphas.bin")
            check(stagedModel.length() == spec.modelBytes && sha256(stagedModel) == spec.modelSha256) {
                "فشل التحقق من بصمة نموذج ${spec.pair}"
            }
            val destination = pairDirectory(spec.pair)
            destination.deleteRecursively()
            check(staging.renameTo(destination)) { "تعذر تثبيت نموذج ${spec.pair}" }
            check(isPairInstalled(spec.pair)) { "ملفات نموذج ${spec.pair} ناقصة أو غير سليمة" }
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun downloadAndDecompress(
        url: String,
        destination: File,
        pair: PairSpec,
        isModel: Boolean,
        onProgress: (String, Long, Long) -> Unit
    ) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 30_000
            readTimeout = 120_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Alaa.Translate-Android")
        }
        val compressed = File(destination.parentFile, destination.name + ".gz.part")
        val outputPart = File(destination.parentFile, destination.name + ".part")
        try {
            connection.connect()
            require(connection.responseCode == HttpURLConnection.HTTP_OK &&
                connection.url.protocol == "https" && connection.url.host == "storage.googleapis.com") {
                "مصدر نموذج الترجمة غير متاح أو غير موثوق"
            }
            val total = connection.contentLengthLong
            require(total > 0L && total <= MAX_COMPRESSED_BYTES) {
                "حجم ملف نموذج الترجمة غير متوقع"
            }
            connection.inputStream.use { input ->
                FileOutputStream(compressed).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var countTotal = 0L
                    var lastReport = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        countTotal += count
                        require(countTotal <= MAX_COMPRESSED_BYTES) { "تجاوز التنزيل الحد المسموح" }
                        output.write(buffer, 0, count)
                        if (countTotal - lastReport >= 512 * 1024) {
                            onProgress("${pair.pair}/${destination.name}", countTotal, total)
                            lastReport = countTotal
                        }
                    }
                    output.fd.sync()
                    require(countTotal == total) { "تنزيل غير مكتمل: ${destination.name}" }
                    onProgress("${pair.pair}/${destination.name}", countTotal, total)
                }
            }

            val digest = MessageDigest.getInstance("SHA-256")
            GZIPInputStream(BufferedInputStream(FileInputStream(compressed))).use { input ->
                FileOutputStream(outputPart).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        require(written <= MAX_UNCOMPRESSED_BYTES) { "ملف ترجمة أكبر من الحد المسموح" }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                    require(written > 1_000L) { "ملف ترجمة فارغ أو غير صالح" }
                    if (isModel) {
                        require(written == pair.modelBytes) { "حجم نموذج ${pair.pair} غير مطابق" }
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        require(actual == pair.modelSha256) { "فشل SHA-256 لنموذج ${pair.pair}" }
                    }
                }
            }
            check(outputPart.renameTo(destination)) { "تعذر حفظ ${destination.name}" }
        } finally {
            connection.disconnect()
            compressed.delete()
            outputPart.delete()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
