package com.example.soundguytoolkit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.CompoundButton
import androidx.core.content.ContextCompat

/** Un interruptor de un bloque dipswitch: arriba es ON. Muestra su número y su valor binario. */
class DipSwitch(context: Context, attrs: AttributeSet?) : CompoundButton(context, attrs) {

    /** Posición en el bloque, empezando por 0. */
    var position = 0
        set(value) {
            field = value
            contentDescription = context.getString(R.string.dmx_interruptor, value + 1, 1 shl value)
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val slotPaint = fill(R.color.dip_slot)
    private val sliderPaint = fill(R.color.dip_slider)
    private val focusPaint = fill(R.color.dip_slider).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
    }
    private val numberPaint = text(18f, Typeface.BOLD)
    private val valuePaint = text(14f, Typeface.NORMAL)

    init {
        isClickable = true
        isFocusable = true
        background = null
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    override fun getAccessibilityClassName(): CharSequence = "android.widget.Switch"

    override fun onDraw(canvas: Canvas) {
        val center = width / 2f
        val half = minOf(width * 0.34f, 16 * density)
        val top = numberPaint.textSize * 1.6f
        val bottom = height - valuePaint.textSize * 1.6f
        val radius = 3 * density
        val inset = 3 * density

        canvas.drawText((position + 1).toString(), center, numberPaint.textSize * 1.1f, numberPaint)
        canvas.drawText((1 shl position).toString(), center, height - valuePaint.textSize * 0.3f, valuePaint)
        canvas.drawRoundRect(center - half, top, center + half, bottom, radius, radius, slotPaint)

        val middle = (top + bottom) / 2
        val sliderTop = if (isChecked) top + inset else middle
        val sliderBottom = if (isChecked) middle else bottom - inset
        canvas.drawRoundRect(
            center - half + inset, sliderTop, center + half - inset, sliderBottom,
            radius, radius, sliderPaint
        )
        if (isFocused || isPressed) {
            canvas.drawRoundRect(center - half, top, center + half, bottom, radius, radius, focusPaint)
        }
    }

    private fun fill(colorRes: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, colorRes)
    }

    private fun text(sizeSp: Float, weight: Int) = fill(R.color.dip_slider).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, sizeSp, resources.displayMetrics
        )
        typeface = Typeface.create("sans-serif-condensed", weight)
        textAlign = Paint.Align.CENTER
    }
}
