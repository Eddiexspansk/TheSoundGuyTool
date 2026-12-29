package com.example.soundguytoolkit

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.textfield.TextInputLayout

class TempoActivity : AppCompatActivity() {

    private lateinit var field: TextInputLayout
    private val cells = mutableListOf<Cell>()
    private val tempo = TapTempo()
    private var touchCounted = false

    private class Cell(val view: TextView, val division: Int, val modifier: Double)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tempo)
        field = findViewById(R.id.til_bpm)

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        buildTable(findViewById(R.id.table))
        setUpTapButton(findViewById(R.id.btn_tap))
        field.editText?.doAfterTextChanged { update() }
    }

    override fun onResume() {
        super.onResume()
        update()
    }

    /** Cuenta al tocar, no al soltar: es más preciso. El clic queda para teclado y accesibilidad. */
    @SuppressLint("ClickableViewAccessibility")
    private fun setUpTapButton(button: View) {
        button.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchCounted = true
                    onTap(event.eventTime)
                }
                MotionEvent.ACTION_CANCEL -> touchCounted = false
            }
            false
        }
        button.setOnClickListener {
            if (!touchCounted) onTap(SystemClock.uptimeMillis())
            touchCounted = false
        }
    }

    private fun onTap(time: Long) {
        val bpm = tempo.tap(time) ?: return
        field.editText?.setText(getString(R.string.tempo_valor, bpm))
        field.editText?.clearFocus()
    }

    private fun buildTable(table: TableLayout) {
        val header = TableRow(this)
        header.addView(cell("", Gravity.START))
        for (name in listOf(R.string.tempo_normal, R.string.tempo_puntillo, R.string.tempo_tresillo)) {
            header.addView(cell(getString(name), Gravity.END))
        }
        table.addView(header)

        val names = resources.getStringArray(R.array.figuras)
        names.forEachIndexed { index, name ->
            val row = TableRow(this)
            row.addView(cell(name, Gravity.START))
            for (modifier in listOf(1.0, TempoCalculator.DOTTED, TempoCalculator.TRIPLET)) {
                val view = cell("", Gravity.END)
                TextViewCompat.setTextAppearance(view, R.style.Text_Label)
                view.textSize = 18f
                view.setTextColor(ContextCompat.getColor(this, R.color.ink))
                cells.add(Cell(view, 1 shl index, modifier))
                row.addView(view)
            }
            table.addView(row)
        }
    }

    private fun cell(text: String, gravity: Int) = TextView(this).apply {
        TextViewCompat.setTextAppearance(this, R.style.Text_Body_Condensed)
        this.text = text
        this.gravity = gravity or Gravity.CENTER_VERTICAL
        val isNumber = gravity == Gravity.END
        val padding = (6 * resources.displayMetrics.density).toInt()
        setPadding(if (isNumber) padding else 0, padding, 0, padding)
    }

    private fun update() {
        val bpm = field.readDecimal(positive = true)
        for (cell in cells) {
            cell.view.text = bpm?.let {
                getString(R.string.un_decimal, TempoCalculator.millis(it, cell.division, cell.modifier))
            } ?: getString(R.string.sin_lectura)
        }
    }
}
