package com.smartassist.offline.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Draws a persistent, smoothly animating Gemini-inspired gradient glow
 * along all 4 edges of the screen so the user always knows the assistant is open.
 */
class GeminiEdgeGlowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val colors = intArrayOf(
        Color.parseColor("#4285F4"), // Gemini Blue
        Color.parseColor("#9B72CB"), // Gemini Purple
        Color.parseColor("#D96570"), // Gemini Pink
        Color.parseColor("#F49C46"), // Gemini Amber
        Color.parseColor("#4285F4")  // Wrap smoothly
    )

    private var shader: SweepGradient? = null
    private val matrix = Matrix()
    private val rect = RectF()
    private var rotationAngle = 0f

    private val outerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(24f)
        alpha = 70
    }

    private val midGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(12f)
        alpha = 135
    }

    private val coreStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(4f)
        alpha = 255
    }

    private val animator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 4200L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { animation ->
            rotationAngle = animation.animatedValue as Float
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            shader = SweepGradient(w / 2f, h / 2f, colors, null)
            outerGlowPaint.shader = shader
            midGlowPaint.shader = shader
            coreStrokePaint.shader = shader
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isRunning) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val currentShader = shader ?: return

        matrix.setRotate(rotationAngle, width / 2f, height / 2f)
        currentShader.setLocalMatrix(matrix)

        val cornerRadius = dp(28f)
        val pad = dp(2f)
        rect.set(pad, pad, width - pad, height - pad)

        // Layered strokes render fast on hardware acceleration with zero BlurMaskFilter glitches
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, outerGlowPaint)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, midGlowPaint)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, coreStrokePaint)
    }

    private fun dp(value: Float): Float =
        value * resources.displayMetrics.density
}
