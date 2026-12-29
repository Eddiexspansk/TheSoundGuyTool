package com.example.soundguytoolkit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat

/** Columna LED con escala en dB y un segmento que retiene el pico. */
class LevelLadderView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var level = MIN_DB
    private var peak = MIN_DB

    private val green = ContextCompat.getColor(context, R.color.led_green)
    private val amber = ContextCompat.getColor(context, R.color.led_amber)
    private val red = ContextCompat.getColor(context, R.color.led_red)

    private val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ink_muted)
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics
        )
        typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
    }

    fun setLevels(level: Double, peak: Double) {
        this.level = level
        this.peak = peak
        invalidate()
    }

    fun clear() = setLevels(MIN_DB, MIN_DB)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val textHeight = textPaint.textSize
        val labelWidth = textPaint.measureText("130") + textHeight * 0.6f
        val top = textHeight / 2
        val step = (height - textHeight) / SEGMENTS
        val gap = step * 0.24f
        val peakIndex = segmentOf(peak)

        for (i in 0 until SEGMENTS) {
            val from = MIN_DB + i * DB_PER_SEGMENT
            val bottom = top + (SEGMENTS - i) * step
            ledPaint.color = when {
                from >= RED_DB -> red
                from >= AMBER_DB -> amber
                else -> green
            }
            ledPaint.alpha = if (level > from || i == peakIndex) 255 else 38
            canvas.drawRoundRect(
                labelWidth, bottom - step + gap, width.toFloat(), bottom, gap, gap, ledPaint
            )
        }

        // En pantallas bajas se rotula de 20 en 20 para que los números no se pisen
        val every = if (step * 10 / DB_PER_SEGMENT > textHeight * 1.3) 10 else 20
        for (db in MIN_DB.toInt()..MAX_DB.toInt() step every) {
            val y = top + ((MAX_DB - db) / DB_PER_SEGMENT * step).toFloat()
            canvas.drawText(db.toString(), labelWidth - textHeight * 0.6f, y + textHeight * 0.35f, textPaint)
        }
    }

    private fun segmentOf(db: Double): Int =
        if (db <= MIN_DB) -1
        else ((db - MIN_DB) / DB_PER_SEGMENT).toInt().coerceAtMost(SEGMENTS - 1)

    private companion object {
        const val MIN_DB = 20.0
        const val MAX_DB = 130.0
        const val DB_PER_SEGMENT = 2.5
        const val SEGMENTS = 44
        const val AMBER_DB = 85.0
        const val RED_DB = 100.0
    }
}
