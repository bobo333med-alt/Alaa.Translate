package tn.alaa.translate

import android.content.Context
import android.os.StatFs
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads one explicitly requested, pinned, open-license ASR model.
 * Translation and recognition never use this network path.
 */
class ModelInstaller(private val context: Context) {
    companion object {
        const val MODEL_DIR = "sherpa-onnx-omnilingual-asr-1600-languages-300M-ctc-v2-int8-2026-02-05"
        private const val ARCHIVE_NAME = "$MODEL_DIR.tar.bz2"
        private const val MODEL_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/$ARCHIVE_NAME"
        private const val ARCHIVE_SHA256 =
            "951b32409aade32bd525310bb39e9666773ba3fc611a39e817f620936d76c631"
        private const val MAX_ARCHIVE_BYTES = 350L * 1024L * 1024L
        private const val MAX_MODEL_BYTES = 500L * 1024L * 1024L
    }

    fun modelDirectory(): File = File(context.filesDir, "models/$MODEL_DIR")

    fun isInstalled(): Boolean {
        val dir = modelDirectory()
        val model = File(dir, "model.int8.onnx")
        val tokens = File(dir, "tokens.txt")
        val license = File(dir, "LICENSE")
        return model.isFile && model.length() > 100_000_000L &&
            tokens.isFile && tokens.length() > 10_000L && license.isFile
    }

    fun install(onProgress: (Long, Long) -> Unit): File {
        if (isInstalled()) return modelDirectory()

        val availableBytes = StatFs(context.filesDir.path).availableBytes
        if (availableBytes < 700L * 1024L * 1024L) {
            error("يلزم توفير 700 MB على الأقل للتنزيل وفك الضغط بأمان")
        }
        val modelsRoot = File(context.filesDir, "models")
        if (!modelsRoot.exists() && !modelsRoot.mkdirs()) {
            error("لا يمكن إنشاء مجلد النماذج")
        }
        val archive = File(context.filesDir, ARCHIVE_NAME)
        val partial = File(context.filesDir, "$ARCHIVE_NAME.part")
        val staging = File(modelsRoot, "$MODEL_DIR.installing")
        archive.delete()
        partial.delete()
        staging.deleteRecursively()
        if (!staging.mkdirs()) error("لا يمكن إنشاء مجلد التثبيت المؤقت")

        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 30_000
            readTimeout = 180_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Alaa.Translate-Android")
        }

        try {
            connection.connect()
            val finalHost = connection.url.host.lowercase()
            if (connection.responseCode != HttpURLConnection.HTTP_OK || connection.url.protocol != "https" ||
                !(finalHost == "github.com" || finalHost.endsWith(".githubusercontent.com")) ) {
                error("مصدر تنزيل النموذج غير موثوق أو غير متاح")
            }
            val total = connection.contentLengthLong
            if (total <= 0L || total > MAX_ARCHIVE_BYTES) {
                error("حجم أرشيف النموذج غير متوقع")
            }
            connection.inputStream.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    var lastReport = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        downloaded += count
                        if (downloaded > MAX_ARCHIVE_BYTES) error("تجاوز التنزيل الحد المسموح")
                        output.write(buffer, 0, count)
                        if (downloaded - lastReport >= 1024 * 1024) {
                            onProgress(downloaded, total)
                            lastReport = downloaded
                        }
                    }
                    output.fd.sync()
                    onProgress(downloaded, total)
                    if (downloaded != total) error("التنزيل غير مكتمل")
                }
            }
            if (sha256(partial) != ARCHIVE_SHA256) {
                error("فشل التحقق من سلامة ملف النموذج (SHA-256)")
            }
            if (!partial.renameTo(archive)) error("تعذر تجهيز أرشيف النموذج")

            extractRequiredFiles(archive, staging)
            val finalDir = modelDirectory()
            finalDir.deleteRecursively()
            if (!staging.renameTo(finalDir)) error("تعذر تثبيت ملفات النموذج")
            if (!isInstalled()) {
                finalDir.deleteRecursively()
                error("ملفات النموذج ناقصة أو غير صالحة")
            }
            return finalDir
        } finally {
            connection.disconnect()
            partial.delete()
            archive.delete()
            staging.deleteRecursively()
        }
    }

    private fun extractRequiredFiles(archive: File, destination: File) {
        val required = setOf("model.int8.onnx", "tokens.txt", "LICENSE")
        val found = mutableSetOf<String>()
        TarArchiveInputStream(
            BZip2CompressorInputStream(BufferedInputStream(FileInputStream(archive)))
        ).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                if (entry.isDirectory || entry.isSymbolicLink || entry.isLink) continue
                val normalized = entry.name.replace('\\', '/').removePrefix("./")
                if (!normalized.startsWith("$MODEL_DIR/")) continue
                val name = normalized.removePrefix("$MODEL_DIR/")
                if (name !in required) continue
                if (entry.size <= 0L || entry.size > MAX_MODEL_BYTES) {
                    error("حجم ملف داخل النموذج غير مقبول")
                }
                val output = File(destination, name)
                FileOutputStream(output).use { stream ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        val count = tar.read(buffer)
                        if (count < 0) break
                        copied += count
                        if (copied > entry.size) error("ملف أرشيف غير صالح")
                        stream.write(buffer, 0, count)
                    }
                    if (copied != entry.size) error("ملف نموذج غير مكتمل: $name")
                    stream.fd.sync()
                }
                found.add(name)
            }
        }
        if (found != required) error("الأرشيف لا يحتوي جميع ملفات النموذج المطلوبة")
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
