package com.smartassist.offline.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.nl.translate.TranslateLanguage
import com.smartassist.offline.R
import com.smartassist.offline.translation.OfflineTranslator

/**
 * System text-selection button #1 ("ترجمة للعربية").
 * Supports both ACTION_PROCESS_TEXT (floating text selection menu)
 * and ACTION_SEND (Share menu fallback for apps that restrict PROCESS_TEXT).
 */
class TranslateToArabicActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_translate_popup)

        val selectedText =
            intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: ""

        val tvDetectedLang: TextView = findViewById(R.id.tvDetectedLang)
        val tvTranslatedResult: TextView = findViewById(R.id.tvTranslatedResult)
        val btnPopupCopy: TextView = findViewById(R.id.btnPopupCopy)
        val btnPopupClose: TextView = findViewById(R.id.btnPopupClose)

        btnPopupClose.setOnClickListener { finish() }

        btnPopupCopy.setOnClickListener {
            val result = tvTranslatedResult.text?.toString().orEmpty()
            if (result.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Translation", result))
                Toast.makeText(this, R.string.status_copied, Toast.LENGTH_SHORT).show()
            }
            finish()
        }

        if (selectedText.isBlank()) {
            tvTranslatedResult.text = getString(R.string.status_no_text)
            return
        }

        OfflineTranslator.translateOffline(
            text = selectedText,
            targetLang = TranslateLanguage.ARABIC,
            onSuccess = { result ->
                tvDetectedLang.text = "من ${result.detectedLanguageNameAr}"
                tvTranslatedResult.text = result.translatedText
            },
            onMissingModel = { missingName ->
                tvDetectedLang.text = "حزمة مفقودة"
                tvTranslatedResult.text = "يرجى تنزيل حزمة «$missingName» من إعدادات المساعد الذكي أولاً."
            },
            onError = { errorMsg ->
                tvTranslatedResult.text = errorMsg
            }
        )
    }
}
