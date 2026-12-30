package tn.alaa.translate

/**
 * Thin JNI bridge to the local Mozilla/Bergamot-compatible translation runtime.
 * Model files must be installed and verified before calling loadModel().
 */
class OfflineTranslationEngine {
    companion object {
        init {
            System.loadLibrary("alaa_mt_runtime")
        }

        private const val ERROR_PREFIX = "__ALAA_TRANSLATION_ERROR__:"
    }

    private external fun nativeLoadModel(
        modelPath: String,
        vocabularyPath: String,
        shortlistPath: String,
        cacheKey: String
    ): String

    private external fun nativeTranslate(text: String, cacheKey: String): String

    fun loadModel(
        modelPath: String,
        vocabularyPath: String,
        shortlistPath: String,
        cacheKey: String
    ) {
        val error = nativeLoadModel(modelPath, vocabularyPath, shortlistPath, cacheKey)
        check(error.isBlank()) { error }
    }

    fun translate(text: String, cacheKey: String): String {
        val result = nativeTranslate(text, cacheKey)
        check(!result.startsWith(ERROR_PREFIX)) {
            result.removePrefix(ERROR_PREFIX)
        }
        return result
    }
}
