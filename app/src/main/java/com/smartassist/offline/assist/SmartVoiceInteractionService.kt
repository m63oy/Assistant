package com.smartassist.offline.assist

import android.service.voice.VoiceInteractionService

/**
 * Entry point for Android's Default Digital Assistant role.
 * When set as the default assistant in System Settings, long-pressing the Power button
 * (Android 12+) launches SmartVoiceInteractionSessionService.
 */
class SmartVoiceInteractionService : VoiceInteractionService()
