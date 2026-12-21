package com.smartassist.offline.assist

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.View
import com.smartassist.offline.overlay.OverlayController
import com.smartassist.offline.service.ScreenTextAccessibilityService

/**
 * Displays the Gemini-like persistent edge-glow overlay directly over the current app,
 * captures the screen screenshot (via assistant API or Accessibility fallback), and
 * extracts selectable text offline using ML Kit OCR.
 */
class SmartVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    private var overlayController: OverlayController? = null
    private var handledScreenshot = false

    override fun onCreateContentView(): View {
        val controller = OverlayController(
            context = context,
            onDismissRequested = { hide() }
        )
        overlayController = controller
        return controller.rootView
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        handledScreenshot = false

        // Wait briefly for system screenshot delivery; fall back to AccessibilityService if needed
        overlayController?.rootView?.postDelayed({
            if (!handledScreenshot) {
                ScreenTextAccessibilityService.instance?.captureScreenshot { bitmap ->
                    if (!handledScreenshot && bitmap != null) {
                        handledScreenshot = true
                        overlayController?.processScreenshot(bitmap)
                    }
                }
            }
        }, 450L)
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        super.onHandleScreenshot(screenshot)
        if (screenshot != null) {
            handledScreenshot = true
            overlayController?.rootView?.post {
                overlayController?.processScreenshot(screenshot)
            }
        }
    }

    override fun onHide() {
        overlayController?.destroy()
        overlayController = null
        super.onHide()
    }
}
