package com.smartassist.offline.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.nl.translate.TranslateLanguage
import com.smartassist.offline.R
import com.smartassist.offline.translation.OfflineTranslator

/**
 * System text-selection button #2 ("ترجمة الكتابة").
 * Intended for editable text fields: auto-detects the selected text language,
 * shows a compact inline-style language picker popup right inside the same flow
 * (no full-screen overlay), translates offline, and replaces the selected text
 * directly in the input field via RESULT_OK + EXTRA_PROCESS_TEXT.
 */
class TranslateInputActivity : AppCompatActivity() {

    private var selectedText: String = ""
    private var isReadOnly: Boolean = false
    private var detectedLangCode: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        isReadOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)

        if (selectedText.isBlank()) {
            finish()
            return
        }

        // Only replace inside editable text fields; gently notify if used on read-only text
        if (isReadOnly) {
            Toast.makeText(
                this,
                "هذا الزر مخصص لشريط الكتابة فقط. استخدم «ترجمة للعربية» للنصوص العادية.",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        setContentView(R.layout.activity_translate_picker)

        val tvPickerDetected: TextView = findViewById(R.id.tvPickerDetected)
        val tvPickerProgress: TextView = findViewById(R.id.tvPickerProgress)

        val btnLangEn: TextView = findViewById(R.id.btnLangEn)
        val btnLangFr: TextView = findViewById(R.id.btnLangFr)
        val btnLangRu: TextView = findViewById(R.id.btnLangRu)
        val btnLangAr: TextView = findViewById(R.id.btnLangAr)

        OfflineTranslator.detectLanguage(selectedText) { code ->
            detectedLangCode = code
            val nameAr = OfflineTranslator.languageDisplayNameAr(code)
            tvPickerDetected.text = "اللغة المكتشفة تلقائياً: $nameAr"
        }

        val handleSelection: (String) -> Unit = { targetCode ->
            tvPickerProgress.visibility = View.VISIBLE
            btnLangEn.isEnabled = false
            btnLangFr.isEnabled = false
            btnLangRu.isEnabled = false
            btnLangAr.isEnabled = false

            OfflineTranslator.translateOffline(
                text = selectedText,
                targetLang = targetCode,
                forcedSourceLang = detectedLangCode,
                onSuccess = { result ->
                    if (!isReadOnly) {
                        val reply = Intent().apply {
                            putExtra(Intent.EXTRA_PROCESS_TEXT, result.translatedText)
                        }
                        setResult(Activity.RESULT_OK, reply)
                    } else {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Translation", result.translatedText))
                        Toast.makeText(this, R.string.status_copied, Toast.LENGTH_SHORT).show()
                    }
                    finish()
                },
                onMissingModel = { missingName ->
                    Toast.makeText(
                        this,
                        "يرجى تنزيل حزمة «$missingName» من الإعدادات أولاً",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                },
                onError = { msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    finish()
                }
            )
        }

        btnLangEn.setOnClickListener { handleSelection(TranslateLanguage.ENGLISH) }
        btnLangFr.setOnClickListener { handleSelection(TranslateLanguage.FRENCH) }
        btnLangRu.setOnClickListener { handleSelection(TranslateLanguage.RUSSIAN) }
        btnLangAr.setOnClickListener { handleSelection(TranslateLanguage.ARABIC) }
    }
}
