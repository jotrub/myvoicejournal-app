package com.myvoicejournal.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/** Draws the recent audio levels as a scrolling bar meter. */
class WaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val barCount = 48
    private val levels = FloatArray(barCount)
    private var head = 0
    private var filled = 0

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1B6E5A.toInt()
    }

    fun addLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        levels[head] = clamped
        head = (head + 1) % barCount
        if (filled < barCount) filled++
        invalidate()
    }

    fun reset() {
        java.util.Arrays.fill(levels, 0f)
        head = 0
        filled = 0
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val gap = 4f
        val barWidth = (width.toFloat() - gap * (barCount - 1)) / barCount
        val centerY = height / 2f
        val minBar = 4f
        for (i in 0 until filled) {
            val index = (head - 1 - i + barCount * 2) % barCount
            val level = levels[index]
            val half = (minBar + level * (height - minBar)) / 2f
            val left = width - barWidth - i * (barWidth + gap)
            if (left + barWidth < 0) break
            canvas.drawRect(left, centerY - half, left + barWidth, centerY + half, paint)
        }
    }

    fun setBarColor(color: Int) {
        paint.color = color
        invalidate()
    }
}
