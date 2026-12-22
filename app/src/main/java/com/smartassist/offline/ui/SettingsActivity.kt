package com.smartassist.offline.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.smartassist.offline.R
import com.smartassist.offline.assist.AssistTriggerActivity
import com.smartassist.offline.service.ScreenTextAccessibilityService
import com.smartassist.offline.translation.LanguageModelInfo
import com.smartassist.offline.translation.ModelState
import com.smartassist.offline.translation.OfflineModelManager
import java.util.Locale

/**
 * Guided setup & offline language manager.
 * Hidden from the app drawer (no CATEGORY_LAUNCHER) — opened from the overlay's
 * bottom Settings button or from the Quick Settings Tile.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var tvOverallStatus: TextView
    private lateinit var btnTestOverlay: MaterialButton
    private lateinit var btnPermOverlay: MaterialButton
    private lateinit var btnPermAssistant: MaterialButton
    private lateinit var btnPermAccessibility: MaterialButton
    private lateinit var llLanguages: LinearLayout

    private lateinit var modelManager: OfflineModelManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        tvOverallStatus = findViewById(R.id.tvOverallStatus)
        btnTestOverlay = findViewById(R.id.btnTestOverlay)
        btnPermOverlay = findViewById(R.id.btnPermOverlay)
        btnPermAssistant = findViewById(R.id.btnPermAssistant)
        btnPermAccessibility = findViewById(R.id.btnPermAccessibility)
        llLanguages = findViewById(R.id.llLanguages)

        modelManager = OfflineModelManager(this)
        modelManager.setListener { updatedList ->
            renderLanguageModels(updatedList)
            updateOverallStatus()
        }

        btnTestOverlay.setOnClickListener {
            val intent = Intent(this, AssistTriggerActivity::class.java).apply {
                putExtra(AssistTriggerActivity.EXTRA_CAPTURE_SCREEN, true)
            }
            startActivity(intent)
        }

        btnPermOverlay.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnPermAssistant.setOnClickListener {
            val intent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
            startActivity(intent)
        }

        btnPermAccessibility.setOnClickListener {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionsUi()
        renderLanguageModels(modelManager.getModels())
        updateOverallStatus()
    }

    override fun onDestroy() {
        modelManager.release()
        super.onDestroy()
    }

    private fun renderLanguageModels(models: List<LanguageModelInfo>) {
        llLanguages.removeAllViews()
        val inflater = LayoutInflater.from(this)

        for (item in models) {
            val card = inflater.inflate(R.layout.item_language_model, llLanguages, false)
            val tvLangName: TextView = card.findViewById(R.id.tvLangName)
            val tvLangSizeStatus: TextView = card.findViewById(R.id.tvLangSizeStatus)
            val btnAction: MaterialButton = card.findViewById(R.id.btnAction)
            val pbDownload: ProgressBar = card.findViewById(R.id.pbDownload)

            tvLangName.text = "${item.displayNameAr} (${item.displayNameNative})"

            val downloadedStr = String.format(Locale.US, "%.1f", item.downloadedMb)
            val totalStr = String.format(Locale.US, "%.0f", item.approxSizeMb)
            val remainingStr = String.format(Locale.US, "%.1f", item.remainingMb)

            pbDownload.progress = item.progressPercent

            when (item.state) {
                ModelState.NOT_DOWNLOADED -> {
                    tvLangSizeStatus.text = "الحجم: $totalStr ميجابايت • غير منزّل"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                    btnAction.text = getString(R.string.btn_download)
                    btnAction.setBackgroundColor(ContextCompat.getColor(this, R.color.gemini_blue))
                    btnAction.setOnClickListener { modelManager.startOrResumeDownload(item.code) }
                }

                ModelState.DOWNLOADING -> {
                    tvLangSizeStatus.text =
                        "تم تنزيل $downloadedStr / $totalStr م.ب (متبقي $remainingStr م.ب)"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(this, R.color.gemini_blue))
                    btnAction.text = getString(R.string.btn_pause)
                    btnAction.setBackgroundColor(ContextCompat.getColor(this, R.color.status_warn))
                    btnAction.setOnClickListener { modelManager.pauseDownload(item.code) }
                }

                ModelState.PAUSED -> {
                    tvLangSizeStatus.text =
                        "متوقف مؤقتاً عند $downloadedStr / $totalStr م.ب (متبقي $remainingStr م.ب) — التقدم محفوظ"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
                    btnAction.text = getString(R.string.btn_resume)
                    btnAction.setBackgroundColor(ContextCompat.getColor(this, R.color.gemini_blue))
                    btnAction.setOnClickListener { modelManager.startOrResumeDownload(item.code) }
                }

                ModelState.ERROR -> {
                    tvLangSizeStatus.text =
                        "تعذّر الاتصال عند $downloadedStr / $totalStr م.ب — التقدم محفوظ"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(this, R.color.status_error))
                    btnAction.text = getString(R.string.btn_resume)
                    btnAction.setBackgroundColor(ContextCompat.getColor(this, R.color.gemini_blue))
                    btnAction.setOnClickListener { modelManager.startOrResumeDownload(item.code) }
                }

                ModelState.DOWNLOADED -> {
                    tvLangSizeStatus.text = "$totalStr ميجابايت • جاهز للعمل بدون إنترنت ✓"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
                    btnAction.text = getString(R.string.btn_delete)
                    btnAction.setBackgroundColor(ContextCompat.getColor(this, R.color.surface_elevated))
                    btnAction.setOnClickListener { modelManager.deleteModel(item.code) }
                }
            }

            llLanguages.addView(card)
        }
    }

    private fun refreshPermissionsUi() {
        applyPermissionButtonState(btnPermOverlay, Settings.canDrawOverlays(this))
        applyPermissionButtonState(btnPermAssistant, isDefaultAssistant())
        applyPermissionButtonState(btnPermAccessibility, isAccessibilityEnabled())
    }

    private fun applyPermissionButtonState(button: MaterialButton, granted: Boolean) {
        if (granted) {
            button.text = getString(R.string.btn_enabled)
            button.setBackgroundColor(ContextCompat.getColor(this, R.color.status_ok))
        } else {
            button.text = getString(R.string.btn_enable)
            button.setBackgroundColor(ContextCompat.getColor(this, R.color.gemini_blue))
        }
    }

    private fun updateOverallStatus() {
        val allPerms = Settings.canDrawOverlays(this) &&
            isDefaultAssistant() &&
            isAccessibilityEnabled()
        val allModels = modelManager.areAllModelsDownloaded()

        if (allPerms && allModels) {
            tvOverallStatus.text = getString(R.string.status_ready)
            tvOverallStatus.setTextColor(ContextCompat.getColor(this, R.color.status_ok))
        } else {
            tvOverallStatus.text = getString(R.string.status_incomplete)
            tvOverallStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warn))
        }
    }

    private fun isDefaultAssistant(): Boolean {
        val assistant = Settings.Secure.getString(contentResolver, "assistant").orEmpty()
        val voice = Settings.Secure.getString(contentResolver, "voice_interaction_service").orEmpty()
        return assistant.contains(packageName) || voice.contains(packageName)
    }

    private fun isAccessibilityEnabled(): Boolean {
        // Fast reliable check when service is actively connected
        if (ScreenTextAccessibilityService.instance != null) return true

        val expectedComponent = ComponentName(this, ScreenTextAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabledServices.split(':').any { raw ->
            val parsed = ComponentName.unflattenFromString(raw.trim())
            parsed != null &&
                parsed.packageName == expectedComponent.packageName &&
                parsed.className == expectedComponent.className
        }
    }
}
