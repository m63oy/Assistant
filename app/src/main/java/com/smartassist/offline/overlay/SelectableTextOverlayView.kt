package com.smartassist.offline.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.smartassist.offline.R

data class ScreenTextBlock(
    val text: String,
    val rect: RectF,
    var selected: Boolean = false
)

/**
 * Displays recognized screen text blocks right over their original positions
 * and allows tapping individual blocks to select/deselect them for copying or translation.
 */
class SelectableTextOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val blocks = mutableListOf<ScreenTextBlock>()
    var onSelectionChanged: ((List<ScreenTextBlock>) -> Unit)? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.ocr_box_fill)
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
        color = ContextCompat.getColor(context, R.color.ocr_box_stroke)
    }

    private val selectedFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.ocr_box_selected_fill)
    }

    private val selectedStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
        color = ContextCompat.getColor(context, R.color.ocr_box_selected_stroke)
    }

    fun setBlocks(newBlocks: List<ScreenTextBlock>) {
        blocks.clear()
        blocks.addAll(newBlocks)
        invalidate()
        onSelectionChanged?.invoke(getSelectedBlocks())
    }

    fun getAllText(): String =
        blocks.joinToString("\n") { it.text }.trim()

    fun getSelectedBlocks(): List<ScreenTextBlock> =
        blocks.filter { it.selected }

    fun getSelectedOrAllText(): String {
        val selected = getSelectedBlocks()
        return if (selected.isNotEmpty()) {
            selected.joinToString("\n") { it.text }.trim()
        } else {
            getAllText()
        }
    }

    fun clear() {
        blocks.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = dp(6f)
        val pad = dp(3f)
        for (block in blocks) {
            val drawRect = RectF(
                block.rect.left - pad,
                block.rect.top - pad,
                block.rect.right + pad,
                block.rect.bottom + pad
            )
            if (block.selected) {
                canvas.drawRoundRect(drawRect, radius, radius, selectedFillPaint)
                canvas.drawRoundRect(drawRect, radius, radius, selectedStrokePaint)
            } else {
                canvas.drawRoundRect(drawRect, radius, radius, fillPaint)
                canvas.drawRoundRect(drawRect, radius, radius, strokePaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val x = event.x
            val y = event.y
            val hit = blocks.firstOrNull { block ->
                val hitPad = dp(6f)
                x >= block.rect.left - hitPad &&
                    x <= block.rect.right + hitPad &&
                    y >= block.rect.top - hitPad &&
                    y <= block.rect.bottom + hitPad
            }
            if (hit != null) {
                hit.selected = !hit.selected
                invalidate()
                onSelectionChanged?.invoke(getSelectedBlocks())
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun dp(value: Float): Float =
        value * resources.displayMetrics.density
}
