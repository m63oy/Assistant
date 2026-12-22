package com.smartassist.offline.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import com.smartassist.offline.ui.SettingsActivity

/**
 * Quick Settings Tile so the user can open Settings easily even though
 * the app has no launcher icon in the app drawer.
 */
class AssistantTileService : TileService() {

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, SettingsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                android.app.PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
