package com.smartassist.offline.translation

import android.content.Context
import android.content.SharedPreferences

enum class ModelState {
    NOT_DOWNLOADED,
    DOWNLOADING,
    PAUSED,
    DOWNLOADED,
    ERROR
}

data class LanguageModelInfo(
    val code: String,
    val displayNameAr: String,
    val displayNameNative: String,
    val approxSizeMb: Float = 30f,
    var downloadedMb: Float = 0f,
    var state: ModelState = ModelState.NOT_DOWNLOADED
) {
    val progressPercent: Int
        get() = ((downloadedMb / approxSizeMb) * 100f).toInt().coerceIn(0, 100)

    val remainingMb: Float
        get() = (approxSizeMb - downloadedMb).coerceAtLeast(0f)
}

/**
 * Stores persistent download state and progress so interrupted downloads
 * never lose their saved progress when internet disconnects.
 */
class ModelDownloadPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveProgress(langCode: String, downloadedMb: Float, state: ModelState) {
        prefs.edit()
            .putFloat(keyMb(langCode), downloadedMb)
            .putString(keyState(langCode), state.name)
            .apply()
    }

    fun getDownloadedMb(langCode: String): Float {
        return prefs.getFloat(keyMb(langCode), 0f)
    }

    fun getState(langCode: String): ModelState {
        val raw = prefs.getString(keyState(langCode), ModelState.NOT_DOWNLOADED.name)
        return try {
            ModelState.valueOf(raw ?: ModelState.NOT_DOWNLOADED.name)
        } catch (_: IllegalArgumentException) {
            ModelState.NOT_DOWNLOADED
        }
    }

    fun clear(langCode: String) {
        prefs.edit()
            .remove(keyMb(langCode))
            .remove(keyState(langCode))
            .apply()
    }

    private fun keyMb(code: String) = "mb_$code"
    private fun keyState(code: String) = "state_$code"

    companion object {
        private const val PREFS_NAME = "model_download_prefs"
    }
}
