package com.smartassist.offline.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.smartassist.offline.R
import com.smartassist.offline.service.ScreenTextAccessibilityService
import com.smartassist.offline.translation.OfflineModelManager

/**
 * Guided setup & offline language manager.
 * Hidden from the app drawer (no CATEGORY_LAUNCHER) — opened from the overlay's
 * bottom Settings button or from the Quick Settings Tile.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var tvOverallStatus: TextView
    private lateinit var btnPermOverlay: MaterialButton
    private lateinit var btnPermAssistant: MaterialButton
    private lateinit var btnPermAccessibility: MaterialButton
    private lateinit var rvLanguages: RecyclerView

    private lateinit var modelManager: OfflineModelManager
    private lateinit var adapter: LanguageAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        tvOverallStatus = findViewById(R.id.tvOverallStatus)
        btnPermOverlay = findViewById(R.id.btnPermOverlay)
        btnPermAssistant = findViewById(R.id.btnPermAssistant)
        btnPermAccessibility = findViewById(R.id.btnPermAccessibility)
        rvLanguages = findViewById(R.id.rvLanguages)

        modelManager = OfflineModelManager(this)
        adapter = LanguageAdapter(
            onDownloadOrResume = { code -> modelManager.startOrResumeDownload(code) },
            onPause = { code -> modelManager.pauseDownload(code) },
            onDelete = { code -> modelManager.deleteModel(code) }
        )

        rvLanguages.layoutManager = LinearLayoutManager(this)
        rvLanguages.adapter = adapter

        modelManager.setListener { updatedList ->
            adapter.submitList(updatedList)
            updateOverallStatus()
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
        updateOverallStatus()
    }

    override fun onDestroy() {
        modelManager.release()
        super.onDestroy()
    }

    private fun refreshPermissionsUi() {
        val overlayOk = Settings.canDrawOverlays(this)
        applyPermissionButtonState(btnPermOverlay, overlayOk)

        val assistantOk = isDefaultAssistant()
        applyPermissionButtonState(btnPermAssistant, assistantOk)

        val accessibilityOk = isAccessibilityEnabled()
        applyPermissionButtonState(btnPermAccessibility, accessibilityOk)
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
        val assistant = Settings.Secure.getString(contentResolver, "assistant") ?: return false
        return assistant.contains(packageName)
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(this, ScreenTextAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
    }
}
