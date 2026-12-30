package tn.alaa.translate

import android.content.Context
import io.github.marcosholgado.translatekit.ModelSpec
import io.github.marcosholgado.translatekit.TranslateKit
import io.github.marcosholgado.translatekit.TranslationModel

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
        require(source in setOf("ar", "en", "fr") && target in setOf("ar", "en", "fr")) {
            "هذه النسخة التجريبية تدعم العربية والإنجليزية والفرنسية فقط"
        }
        if (source == target) return input
        ensureInitialized()

        return if (source == "en" || target == "en") {
            translateDirection(source, target, input)
        } else {
            val english = translateDirection(source, "en", input)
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
                    modelPath = FilePath(dir, "model.$suffix.intgemm.alphas.bin"),
                    vocabPaths = listOf(FilePath(dir, "vocab.$suffix.spm")),
                    shortlistPath = FilePath(dir, "lex.50.50.$suffix.s2t.bin"),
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

    private fun FilePath(directory: java.io.File, name: String): String =
        java.io.File(directory, name).absolutePath
}
