package com.example.soundguytoolkit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** Nivel medio de cada minuto. Las barras que superan el límite salen en rojo. */
class LeqChartView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var minutes: List<Double> = emptyList()
    private var limit: Double? = null

    private val density = resources.displayMetrics.density
    private val normal = ContextCompat.getColor(context, R.color.led_green)
    private val over = ContextCompat.getColor(context, R.color.led_red)
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2 * density }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ink_muted)
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics
        )
        typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
    }

    /** Niveles y límite en dB ya calibrados. */
    fun show(minutes: List<Double>, limit: Double?) {
        this.minutes = minutes.takeLast(MAX_BARS)
        this.limit = limit
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val values = minutes + listOfNotNull(limit)
        if (values.isEmpty()) return
        val high = ceil((values.maxOrNull()!! + 1) / 10) * 10
        val low = floor((values.minOrNull()!! - 5) / 10) * 10

        val text = textPaint.textSize
        val left = textPaint.measureText("100") + text * 0.5f
        val top = text / 2
        val bottom = height - text / 2
        fun yOf(db: Double) = bottom - ((db - low) / (high - low)).toFloat() * (bottom - top)

        canvas.drawText(high.toInt().toString(), left - text * 0.4f, top + text * 0.35f, textPaint)
        canvas.drawText(low.toInt().toString(), left - text * 0.4f, bottom + text * 0.35f, textPaint)

        val slot = (width - left) / max(minutes.size, MIN_SLOTS)
        val gap = slot * 0.12f
        minutes.forEachIndexed { i, level ->
            barPaint.color = if (limit.let { it != null && level > it }) over else normal
            val x = left + i * slot
            canvas.drawRect(x + gap, yOf(level), x + slot - gap, bottom, barPaint)
        }
        linePaint.color = textPaint.color
        canvas.drawLine(left, bottom, width.toFloat(), bottom, linePaint)
        limit?.let {
            linePaint.color = over
            canvas.drawLine(left, yOf(it), width.toFloat(), yOf(it), linePaint)
        }
    }

    private companion object {
        const val MIN_SLOTS = 15
        const val MAX_BARS = 60
    }
}
