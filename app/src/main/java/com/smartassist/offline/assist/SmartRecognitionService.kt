package com.smartassist.offline.assist

import android.content.Intent
import android.speech.RecognitionService

/**
 * Minimal RecognitionService stub required by Android 12-15 (and OEM skins like
 * Realme UI / ColorOS / MIUI / One UI) so the system includes SmartSystemAssist
 * inside Default Digital Assistant App and Power-Button Assist settings.
 * No audio is recorded and zero internet access is used.
 */
class SmartRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        // Offline screen-text assistant does not record audio.
    }

    override fun onCancel(listener: Callback?) {}

    override fun onStopListening(listener: Callback?) {}
}
