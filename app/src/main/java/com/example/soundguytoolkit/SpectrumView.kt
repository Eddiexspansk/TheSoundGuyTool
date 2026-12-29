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
import kotlin.math.max

/** Barras por tercios de octava con retención de picos. La escala se ajusta sola al nivel. */
class SpectrumView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var bands: DoubleArray? = null
    private var peaks: DoubleArray? = null
    private var highlighted = -1
    private var top = MIN_TOP

    private val barPaint = paint(R.color.tape_medir)
    private val highlightPaint = paint(R.color.led_amber)
    private val peakPaint = paint(R.color.ink)
    private val gridPaint = paint(R.color.panel_raised).apply {
        strokeWidth = resources.displayMetrics.density
    }
    private val textPaint = paint(R.color.ink_muted).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics
        )
        typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    }

    /** Muestra niveles en dB ya calibrados y resalta la banda [highlighted]. */
    fun show(bands: DoubleArray, highlighted: Int) {
        val held = peaks
        peaks = if (held == null) bands.copyOf() else DoubleArray(bands.size) { max(held[it], bands[it]) }
        this.bands = bands
        this.highlighted = highlighted

        // Sube en cuanto hace falta, pero solo baja con margen para que la escala no baile
        val needed = ceil((bands.maxOrNull()!! + 3) / 10) * 10
        if (needed > top || needed < top - 20) top = max(needed, MIN_TOP)
        invalidate()
    }

    fun clearPeaks() {
        peaks = bands?.copyOf()
        invalidate()
    }

    fun clear() {
        bands = null
        peaks = null
        highlighted = -1
        top = MIN_TOP
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val text = textPaint.textSize
        val left = textPaint.measureText("100") + text * 0.5f
        val plotTop = text / 2
        val plotBottom = height - text * 1.7f
        val plotHeight = plotBottom - plotTop

        textPaint.textAlign = Paint.Align.RIGHT
        for (line in 0..SPAN / 10) {
            val y = plotTop + plotHeight * line * 10 / SPAN
            canvas.drawLine(left, y, width.toFloat(), y, gridPaint)
            if (line % 2 == 0) {
                canvas.drawText((top - line * 10).toInt().toString(), left - text * 0.4f, y + text * 0.35f, textPaint)
            }
        }

        val slot = (width - left) / SpectrumAnalyzer.BAND_COUNT
        val gap = slot * 0.12f
        val mark = max(2 * resources.displayMetrics.density, 2f)
        fun yOf(db: Double) =
            plotBottom - ((db - top + SPAN) / SPAN).coerceIn(0.0, 1.0).toFloat() * plotHeight

        for (i in 0 until SpectrumAnalyzer.BAND_COUNT) {
            val x = left + i * slot
            bands?.let {
                val paint = if (i == highlighted) highlightPaint else barPaint
                canvas.drawRect(x + gap, yOf(it[i]), x + slot - gap, plotBottom, paint)
            }
            peaks?.let {
                val y = yOf(it[i])
                if (y < plotBottom) canvas.drawRect(x + gap, y - mark, x + slot - gap, y, peakPaint)
            }
        }

        // Solo se rotulan las octavas; si no caben, una de cada dos
        textPaint.textAlign = Paint.Align.CENTER
        val step = if (slot * 3 > textPaint.measureText("0000")) 3 else 6
        for (i in 2 until SpectrumAnalyzer.BAND_COUNT step step) {
            val label = bandLabel(NOMINAL_BANDS[i]).removeSuffix(".5")
            canvas.drawText(label, left + (i + 0.5f) * slot, height - text * 0.3f, textPaint)
        }
    }

    private fun paint(colorRes: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, colorRes)
    }

    private companion object {
        const val SPAN = 60
        const val MIN_TOP = 40.0
    }
}
