package tn.alaa.translate

import android.content.Context
import io.github.marcosholgado.translatekit.ModelSpec
import io.github.marcosholgado.translatekit.TranslateKit
import io.github.marcosholgado.translatekit.TranslationModel
import java.io.File

/**
 * Local-only text translation. Arabic/French translation pivots through
 * English using Mozilla's two directional model pairs.
 */
class LocalTranslationManager(
    context: Context,
    private val installer: MozillaTranslationInstaller
) {
    private val appContext = context.applicationContext
    private val loaded = mutableMapOf<String, TranslationModel>()
    private var initialized = false

    private fun ensureInitialized() {
        if (initialized) return
        TranslateKit.init(appContext)
        check(TranslateKit.isInitialized()) {
            "محرك الترجمة المحلي غير متاح على هذا الجهاز"
        }
        initialized = true
    }

    fun translate(source: String, target: String, input: String): String {
        require(input.isNotBlank()) { "اكتب النص الذي تريد ترجمته" }
        require(source in setOf("auto", "ar", "en", "fr") && target in setOf("ar", "en", "fr")) {
            "هذه النسخة التجريبية تدعم العربية والإنجليزية والفرنسية فقط"
        }
        ensureInitialized()
        val resolvedSource = if (source == "auto") {
            val detected = TranslateKit.detectLanguage(input)
            require(detected.confidence >= 0.55f) {
                "لم أتمكن من تحديد لغة النص بثقة كافية؛ اختر لغة المصدر يدوياً."
            }
            when (detected.language.lowercase().substringBefore("-")) {
                "ar", "ara" -> "ar"
                "en", "eng" -> "en"
                "fr", "fra", "fre" -> "fr"
                else -> throw IllegalArgumentException(
                    "اكتُشفت لغة غير مدعومة حالياً: ${detected.language}"
                )
            }
        } else source
        if (resolvedSource == target) return input

        return if (resolvedSource == "en" || target == "en") {
            translateDirection(resolvedSource, target, input)
        } else {
            val english = translateDirection(resolvedSource, "en", input)
            translateDirection("en", target, english)
        }
    }

    private fun translateDirection(source: String, target: String, input: String): String {
        val pair = "$source-$target"
        check(installer.isPairInstalled(pair)) {
            "نموذج الترجمة $pair غير مثبت"
        }
        val model = loaded.getOrPut(pair) {
            val dir = installer.pairDirectory(pair)
            val suffix = pair.replace("-", "")
            TranslateKit.loadModel(
                ModelSpec(
                    sourceLang = source,
                    targetLang = target,
                    modelPath = pathOf(dir, "model.$suffix.intgemm.alphas.bin"),
                    vocabPaths = listOf(pathOf(dir, "vocab.$suffix.spm")),
                    shortlistPath = pathOf(dir, "lex.50.50.$suffix.s2t.bin"),
                    configYaml = null,
                    numWorkers = 1
                )
            )
        }
        return model.translate(input, false).text
    }

    fun close() {
        loaded.values.forEach { try { it.close() } catch (_: Exception) { } }
        loaded.clear()
    }

    private fun pathOf(directory: File, name: String): String =
        File(directory, name).absolutePath
}
