package tn.alaa.translate

import android.content.Context
import android.os.StatFs
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Explicit, checksum-pinned offline TTS model installer.
 * No network is used by OfflineTtsEngine after installation.
 */
class OfflineTtsInstaller(private val context: Context) {
    companion object {
        private const val FR_ARCHIVE = "vits-piper-fr_FR-upmc-medium-int8.tar.bz2"
        private const val FR_SHA256 = "ec4930dd3778e19e6ea2bc0d16c5a50a82f428ba7ee43dceab1df7efbaf9f1d3"
        private const val EN_ARCHIVE = "vits-piper-en_US-libritts_r-medium-int8.tar.bz2"
        private const val EN_SHA256 = "7e4552e239988f4896872822b56e99e0e9e00958164e3f6bdf5ee14391fbe829"
        private const val ESPEAK_ARCHIVE = "espeak-ng-data.tar.bz2"
        private const val ESPEAK_SHA256 = "4135ccf82e1f40613491c0874d4945ae9e9c7840933d8e25a6f9e003d9ebf533"
        private const val AR_MODEL_SHA256 = "c7d97415185e473be829a35d8db1c33f5a93a8dca2469c27d1a79afc97379aad"
        private const val AR_TOKENS_SHA256 = "edfe98c9dd03d52ed8bd8d3cd906e32983cccd4e53b3ebc38f0bd4911276549d"
        private const val AR_VOICES_SHA256 = "129d447a7c9bdce1d5b6cb5ecb789bbfd9f427b7775131a97dfa5638583b3b92"
        private const val GITHUB_BASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"
        private const val HF_BASE = "https://huggingface.co/marwanelamami/nabra-82m-sherpa-onnx/resolve/main/"
        private const val MAX_ARCHIVE_BYTES = 30L * 1024L * 1024L
        private const val MAX_FILE_BYTES = 150L * 1024L * 1024L
    }

    private val root = File(context.filesDir, "models/tts")

    fun languageDirectory(language: String): File = File(root, language)
    fun espeakDirectory(): File = File(root, "espeak-ng-data")

    fun isInstalled(language: String): Boolean {
        val dir = languageDirectory(language)
        val tokens = File(dir, "tokens.txt")
        val model = when (language) {
            "ar" -> File(dir, "model.int8.onnx")
            "fr" -> File(dir, "fr_FR-upmc-medium.onnx")
            "en" -> File(dir, "en_US-libritts_r-medium.onnx")
            else -> return false
        }
        val extrasValid = if (language == "ar") File(dir, "voices.bin").isFile
            else File(dir, "MODEL_CARD").isFile
        return model.isFile && model.length() > 1_000_000L &&
            tokens.isFile && tokens.length() > 100L && extrasValid &&
            File(espeakDirectory(), "phontab").isFile &&
            File(espeakDirectory(), "phondata").isFile
    }

    fun isInstalledAll(): Boolean = listOf("ar", "fr", "en").all(::isInstalled)

    fun install(onProgress: (String, Long, Long) -> Unit) {
        if (isInstalledAll()) return
        val available = StatFs(context.filesDir.path).availableBytes
        require(available >= 350L * 1024L * 1024L) {
            "يلزم توفير 350 MB مساحة فارغة لتثبيت أصوات اللغات الثلاث بأمان"
        }
        val modelsRoot = File(context.filesDir, "models")
        if (!modelsRoot.exists()) check(modelsRoot.mkdirs()) { "تعذر إنشاء مجلد النماذج" }
        val staging = File(modelsRoot, "tts.installing")
        staging.deleteRecursively()
        check(staging.mkdirs()) { "تعذر إنشاء مجلد تثبيت الأصوات" }

        try {
            val frArchive = File(modelsRoot, FR_ARCHIVE)
            val enArchive = File(modelsRoot, EN_ARCHIVE)
            val espeakArchive = File(modelsRoot, ESPEAK_ARCHIVE)

            downloadVerified(GITHUB_BASE + FR_ARCHIVE, frArchive, FR_SHA256, MAX_ARCHIVE_BYTES) {
                done, total -> onProgress("الصوت الفرنسي", done, total)
            }
            extractPiper(
                frArchive, "vits-piper-fr_FR-upmc-medium-int8",
                File(staging, "fr"), "fr_FR-upmc-medium.onnx", true
            )
            frArchive.delete()

            downloadVerified(GITHUB_BASE + EN_ARCHIVE, enArchive, EN_SHA256, MAX_ARCHIVE_BYTES) {
                done, total -> onProgress("الصوت الإنجليزي", done, total)
            }
            extractPiper(
                enArchive, "vits-piper-en_US-libritts_r-medium-int8",
                File(staging, "en"), "en_US-libritts_r-medium.onnx", false
            )
            enArchive.delete()

            downloadVerified(GITHUB_BASE + ESPEAK_ARCHIVE, espeakArchive, ESPEAK_SHA256, MAX_ARCHIVE_BYTES) {
                done, total -> onProgress("بيانات النطق", done, total)
            }
            extractEspeakArchive(espeakArchive, File(staging, "espeak-ng-data"))
            espeakArchive.delete()

            val ar = File(staging, "ar")
            check(ar.mkdirs()) { "تعذر إنشاء مجلد الصوت العربي" }
            val hfFiles = listOf(
                Triple("model.int8.onnx", AR_MODEL_SHA256, 100L * 1024L * 1024L),
                Triple("tokens.txt", AR_TOKENS_SHA256, 1024L * 1024L),
                Triple("voices.bin", AR_VOICES_SHA256, 2L * 1024L * 1024L)
            )
            for ((name, hash, limit) in hfFiles) {
                downloadVerified(HF_BASE + name + "?download=true", File(ar, name), hash, limit) {
                    done, total -> onProgress("الصوت العربي / $name", done, total)
                }
            }
            File(ar, "MODEL_CARD.txt").writeText(
                "Nabra-82M Arabic MSA TTS, single voice af_msa (speaker 0), 24 kHz.\n" +
                    "License: Apache-2.0.\n" +
                    "Source and model card: https://huggingface.co/marwanelamami/nabra-82m-sherpa-onnx\n"
            )

            check(File(staging, "espeak-ng-data/phontab").isFile &&
                File(staging, "espeak-ng-data/phondata").isFile) {
                "بيانات eSpeak غير مكتملة"
            }
            check(listOf("ar", "fr", "en").all { language ->
                val dir = File(staging, language)
                when (language) {
                    "ar" -> File(dir, "model.int8.onnx").length() > 80_000_000L &&
                        File(dir, "tokens.txt").isFile && File(dir, "voices.bin").isFile
                    "fr" -> File(dir, "fr_FR-upmc-medium.onnx").length() > 20_000_000L &&
                        File(dir, "tokens.txt").isFile && File(dir, "MODEL_CARD").isFile
                    else -> File(dir, "en_US-libritts_r-medium.onnx").length() > 20_000_000L &&
                        File(dir, "tokens.txt").isFile && File(dir, "MODEL_CARD").isFile
                }
            }) { "ملفات أحد أصوات النطق ناقصة" }

            val backup = File(modelsRoot, "tts.previous")
            backup.deleteRecursively()
            if (root.exists()) check(root.renameTo(backup)) { "تعذر حفظ تثبيت الأصوات السابق" }
            if (!staging.renameTo(root)) {
                if (backup.exists()) backup.renameTo(root)
                error("تعذر تفعيل أصوات النطق")
            }
            backup.deleteRecursively()
            check(isInstalledAll()) { "فشل التحقق النهائي من أصوات النطق" }
        } finally {
            staging.deleteRecursively()
            File(modelsRoot, FR_ARCHIVE).delete()
            File(modelsRoot, EN_ARCHIVE).delete()
            File(modelsRoot, ESPEAK_ARCHIVE).delete()
        }
    }

    private fun downloadVerified(
        address: String,
        destination: File,
        expectedSha256: String,
        maxBytes: Long,
        onProgress: (Long, Long) -> Unit
    ) {
        destination.parentFile?.let { if (!it.exists()) check(it.mkdirs()) }
        val partial = File(destination.parentFile, destination.name + ".part")
        partial.delete()
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 30_000
            readTimeout = 180_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Alaa.Translate-Android")
        }
        try {
            connection.connect()
            val host = connection.url.host.lowercase()
            val trustedHost = host == "github.com" || host.endsWith(".githubusercontent.com") ||
                host == "huggingface.co" || host.endsWith(".huggingface.co") || host.endsWith(".hf.co")
            require(connection.responseCode == HttpURLConnection.HTTP_OK &&
                connection.url.protocol == "https" && trustedHost) {
                "مصدر تنزيل نموذج النطق غير موثوق أو غير متاح"
            }
            val total = connection.contentLengthLong
            require(total in 1..maxBytes) { "حجم ملف نموذج النطق غير متوقع" }
            connection.inputStream.use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    var lastReport = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= maxBytes) { "تجاوز تنزيل نموذج النطق الحد المسموح" }
                        output.write(buffer, 0, count)
                        if (copied - lastReport >= 512 * 1024L) {
                            onProgress(copied, total)
                            lastReport = copied
                        }
                    }
                    output.fd.sync()
                    require(copied == total) { "تنزيل نموذج النطق غير مكتمل" }
                    onProgress(copied, total)
                }
            }
            require(sha256(partial) == expectedSha256) { "فشل SHA-256 لملف نموذج النطق" }
            check(partial.renameTo(destination)) { "تعذر حفظ ملف نموذج النطق" }
        } finally {
            connection.disconnect()
            partial.delete()
        }
    }

    private fun extractPiper(
        archive: File,
        prefix: String,
        destination: File,
        modelName: String,
        includeEspeak: Boolean
    ) {
        check(destination.mkdirs()) { "تعذر إنشاء مجلد الصوت" }
        val required = setOf(modelName, "tokens.txt", "MODEL_CARD")
        val found = mutableSetOf<String>()
        val espeakDestination = File(destination.parentFile, "espeak-ng-data")
        TarArchiveInputStream(
            BZip2CompressorInputStream(BufferedInputStream(FileInputStream(archive)))
        ).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                val normalized = entry.name.replace('\\', '/').removePrefix("./")
                if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) {
                    error("مسار غير آمن داخل أرشيف الصوت")
                }
                if (entry.isSymbolicLink || entry.isLink) continue
                val marker = "$prefix/"
                if (!normalized.startsWith(marker)) continue
                val relative = normalized.removePrefix(marker)
                val target: File? = when {
                    relative in required && !entry.isDirectory -> File(destination, relative)
                    includeEspeak && relative.startsWith("espeak-ng-data/") ->
                        File(espeakDestination, relative.removePrefix("espeak-ng-data/"))
                    else -> null
                }
                if (target != null) {
                    if (entry.size > MAX_FILE_BYTES) error("ملف صوت أكبر من الحد المسموح")
                    writeTarEntry(tar, entry, target)
                    if (relative in required) found.add(relative)
                }
            }
        }
        check(found == required) { "أرشيف الصوت لا يحتوي الملفات المطلوبة: $prefix" }
    }

    private fun extractEspeakArchive(archive: File, destination: File) {
        check(destination.mkdirs()) { "تعذر إنشاء مجلد بيانات النطق" }
        TarArchiveInputStream(
            BZip2CompressorInputStream(BufferedInputStream(FileInputStream(archive)))
        ).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                val normalized = entry.name.replace('\\', '/').removePrefix("./")
                if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) {
                    error("مسار غير آمن داخل بيانات eSpeak")
                }
                if (entry.isSymbolicLink || entry.isLink) continue
                val parts = normalized.split('/').filter { it.isNotBlank() }
                val relative = if (parts.firstOrNull() == "espeak-ng-data") parts.drop(1).joinToString("/")
                    else normalized
                if (relative.isBlank()) continue
                val target = File(destination, relative)
                if (entry.size > MAX_FILE_BYTES) error("ملف بيانات نطق أكبر من الحد المسموح")
                if (entry.isDirectory) {
                    check(target.mkdirs() || target.isDirectory)
                } else {
                    writeTarEntry(tar, entry, target)
                }
            }
        }
    }

    private fun writeTarEntry(tar: TarArchiveInputStream, entry: org.apache.commons.compress.archivers.tar.TarArchiveEntry, target: File) {
        val parent = target.parentFile ?: error("مسار ملف غير صالح")
        check(parent.mkdirs() || parent.isDirectory)
        val canonicalRoot = File(context.filesDir, "models").canonicalFile
        val canonicalTarget = target.canonicalFile
        require(canonicalTarget.path.startsWith(canonicalRoot.path + File.separator)) {
            "مسار ملف غير آمن"
        }
        FileOutputStream(target).use { output ->
            val buffer = ByteArray(64 * 1024)
            var copied = 0L
            while (true) {
                val count = tar.read(buffer)
                if (count < 0) break
                copied += count
                require(copied <= entry.size && copied <= MAX_FILE_BYTES) { "حجم ملف أرشيف غير صالح" }
                output.write(buffer, 0, count)
            }
            require(copied == entry.size) { "ملف داخل أرشيف الصوت غير مكتمل" }
            output.fd.sync()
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
