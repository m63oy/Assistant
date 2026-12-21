package com.smartassist.offline.assist

import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

/**
 * Spawns SmartVoiceInteractionSession whenever the user triggers the assistant
 * (e.g., long-press Power button).
 */
class SmartVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return SmartVoiceInteractionSession(this)
    }
}
