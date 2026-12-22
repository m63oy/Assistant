package com.smartassist.offline.assist

import android.graphics.Bitmap
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.smartassist.offline.overlay.OverlayController
import com.smartassist.offline.service.ScreenTextAccessibilityService

/**
 * Handles android.intent.action.ASSIST directly (required by many OEM Android
 * builds for Default Digital Assistant listing) AND allows launching the Gemini-like
 * edge-glow + OCR overlay immediately for testing without holding the Power button.
 */
class AssistTriggerActivity : AppCompatActivity() {

    private var overlayController: OverlayController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        window.setGravity(Gravity.CENTER)
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)

        val controller = OverlayController(
            context = this,
            onDismissRequested = { finish() }
        )
        overlayController = controller
        setContentView(controller.rootView)

        val shouldCapture = intent.getBooleanExtra(EXTRA_CAPTURE_SCREEN, true)
        if (shouldCapture) {
            controller.rootView.postDelayed({
                captureScreenWithFallback(controller)
            }, 220L)
        }
    }

    private fun captureScreenWithFallback(controller: OverlayController) {
        val accService = ScreenTextAccessibilityService.instance
        if (accService != null) {
            accService.captureScreenshot { bitmap: Bitmap? ->
                runOnUiThread {
                    controller.processScreenshot(bitmap)
                }
            }
        } else {
            controller.processScreenshot(null)
        }
    }

    override fun onDestroy() {
        overlayController?.destroy()
        overlayController = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CAPTURE_SCREEN = "extra_capture_screen"
    }
}
