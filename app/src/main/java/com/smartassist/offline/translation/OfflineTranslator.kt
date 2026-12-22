package com.smartassist.offline.translation

import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

data class TranslationResult(
    val detectedLanguageCode: String,
    val detectedLanguageNameAr: String,
    val translatedText: String
)

/**
 * 100% offline auto-language detection + Google ML Kit on-device translation.
 * Never makes any network calls during translation.
 */
object OfflineTranslator {

    private val languageIdentifier = LanguageIdentification.getClient(
        LanguageIdentificationOptions.Builder()
            .setConfidenceThreshold(0.45f)
            .build()
    )

    private val modelManager = RemoteModelManager.getInstance()

    private val supportedSourceLanguages = setOf(
        TranslateLanguage.ENGLISH,
        TranslateLanguage.FRENCH,
        TranslateLanguage.RUSSIAN,
        TranslateLanguage.ARABIC
    )

    fun languageDisplayNameAr(code: String): String {
        return when (code) {
            TranslateLanguage.ARABIC -> "العربية"
            TranslateLanguage.ENGLISH -> "الإنجليزية"
            TranslateLanguage.FRENCH -> "الفرنسية"
            TranslateLanguage.RUSSIAN -> "الروسية"
            else -> code.uppercase()
        }
    }

    fun detectLanguage(
        text: String,
        onResult: (String) -> Unit
    ) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            onResult(TranslateLanguage.ENGLISH)
            return
        }

        languageIdentifier.identifyLanguage(cleaned)
            .addOnSuccessListener { langCode ->
                val resolved = when {
                    langCode in supportedSourceLanguages -> langCode
                    cleaned.any { it in '\u0600'..'\u06FF' } -> TranslateLanguage.ARABIC
                    cleaned.any { it in '\u0400'..'\u04FF' } -> TranslateLanguage.RUSSIAN
                    else -> TranslateLanguage.ENGLISH
                }
                onResult(resolved)
            }
            .addOnFailureListener {
                val fallback = when {
                    cleaned.any { it in '\u0600'..'\u06FF' } -> TranslateLanguage.ARABIC
                    cleaned.any { it in '\u0400'..'\u04FF' } -> TranslateLanguage.RUSSIAN
                    else -> TranslateLanguage.ENGLISH
                }
                onResult(fallback)
            }
    }

    fun translateOffline(
        text: String,
        targetLang: String,
        forcedSourceLang: String? = null,
        onSuccess: (TranslationResult) -> Unit,
        onMissingModel: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            onError("النص فارغ")
            return
        }

        val proceedWithSource: (String) -> Unit = { sourceLang ->
            if (sourceLang == targetLang) {
                onSuccess(
                    TranslationResult(
                        detectedLanguageCode = sourceLang,
                        detectedLanguageNameAr = languageDisplayNameAr(sourceLang),
                        translatedText = trimmed
                    )
                )
            } else {
                checkModelsAndTranslate(
                    text = trimmed,
                    sourceLang = sourceLang,
                    targetLang = targetLang,
                    onSuccess = onSuccess,
                    onMissingModel = onMissingModel,
                    onError = onError
                )
            }
        }

        if (forcedSourceLang != null) {
            proceedWithSource(forcedSourceLang)
        } else {
            detectLanguage(trimmed, proceedWithSource)
        }
    }

    private fun checkModelsAndTranslate(
        text: String,
        sourceLang: String,
        targetLang: String,
        onSuccess: (TranslationResult) -> Unit,
        onMissingModel: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val srcModel = TranslateRemoteModel.Builder(sourceLang).build()
        val tgtModel = TranslateRemoteModel.Builder(targetLang).build()

        modelManager.isModelDownloaded(srcModel)
            .addOnSuccessListener { srcOk ->
                if (!srcOk) {
                    onMissingModel(languageDisplayNameAr(sourceLang))
                    return@addOnSuccessListener
                }
                modelManager.isModelDownloaded(tgtModel)
                    .addOnSuccessListener { tgtOk ->
                        if (!tgtOk) {
                            onMissingModel(languageDisplayNameAr(targetLang))
                            return@addOnSuccessListener
                        }
                        runTranslation(text, sourceLang, targetLang, onSuccess, onError)
                    }
                    .addOnFailureListener {
                        onError("تعذر التحقق من حزمة اللغة")
                    }
            }
            .addOnFailureListener {
                onError("تعذر التحقق من حزمة اللغة")
            }
    }

    private fun runTranslation(
        text: String,
        sourceLang: String,
        targetLang: String,
        onSuccess: (TranslationResult) -> Unit,
        onError: (String) -> Unit
    ) {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLang)
            .setTargetLanguage(targetLang)
            .build()

        val translator = Translation.getClient(options)
        translator.translate(text)
            .addOnSuccessListener { translated ->
                translator.close()
                onSuccess(
                    TranslationResult(
                        detectedLanguageCode = sourceLang,
                        detectedLanguageNameAr = languageDisplayNameAr(sourceLang),
                        translatedText = translated
                    )
                )
            }
            .addOnFailureListener { e ->
                translator.close()
                onError(e.localizedMessage ?: "حدث خطأ أثناء الترجمة المحلية")
            }
    }
}
