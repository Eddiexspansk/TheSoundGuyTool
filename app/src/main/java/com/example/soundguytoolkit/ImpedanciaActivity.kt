package com.example.soundguytoolkit

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputLayout

class ImpedanciaActivity : AppCompatActivity() {

    private lateinit var result: TextView
    private lateinit var verdict: TextView
    private lateinit var wiring: MaterialButtonToggleGroup
    private lateinit var minimum: TextInputLayout
    private lateinit var chips: ChipGroup
    private lateinit var empty: View

    private val speakers = mutableListOf<Double>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_impedancia)

        result = findViewById(R.id.tv_result)
        verdict = findViewById(R.id.tv_verdict)
        wiring = findViewById(R.id.toggle_wiring)
        minimum = findViewById(R.id.til_minimum)
        chips = findViewById(R.id.chips)
        empty = findViewById(R.id.tv_empty)

        savedInstanceState?.getDoubleArray(STATE_SPEAKERS)?.let { speakers.addAll(it.toList()) }

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        wiring.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) update() }
        minimum.editText?.doAfterTextChanged { update() }

        val buttons = findViewById<LinearLayout>(R.id.add_buttons)
        for (ohms in COMMON_OHMS) {
            val button = layoutInflater.inflate(R.layout.item_ohms_button, buttons, false) as MaterialButton
            button.text = getString(R.string.ohmios_enteros, ohms)
            button.contentDescription = getString(R.string.impedancia_anadir_caja, ohms)
            button.setOnClickListener {
                speakers.add(ohms.toDouble())
                showSpeakers()
            }
            buttons.addView(button)
        }
    }

    override fun onResume() {
        super.onResume()
        showSpeakers()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDoubleArray(STATE_SPEAKERS, speakers.toDoubleArray())
    }

    private fun showSpeakers() {
        chips.removeAllViews()
        speakers.forEachIndexed { index, ohms ->
            val chip = Chip(this)
            chip.text = getString(R.string.ohmios_enteros, ohms.toInt())
            chip.textSize = 16f
            chip.isCloseIconVisible = true
            chip.closeIconContentDescription = getString(R.string.impedancia_quitar_caja, ohms.toInt())
            val remove = View.OnClickListener {
                speakers.removeAt(index)
                showSpeakers()
            }
            chip.setOnClickListener(remove)
            chip.setOnCloseIconClickListener(remove)
            chips.addView(chip)
        }
        update()
    }

    private fun update() {
        empty.isVisible = speakers.isEmpty()
        val limit = minimum.readDecimal(positive = true)
        if (speakers.isEmpty()) {
            result.setText(R.string.sin_lectura)
            verdict.text = ""
            return
        }
        val parallel = wiring.checkedButtonId == R.id.btn_parallel
        val total = if (parallel) ImpedanceCalculator.parallel(speakers) else ImpedanceCalculator.series(speakers)
        result.text = getString(R.string.ohmios, total)

        // Tres cajas de 8 dan 2,67: el margen solo evita un aviso falso por redondeo
        val tooLow = limit != null && total < limit - 0.01
        verdict.text = when {
            limit == null -> ""
            tooLow -> getString(R.string.impedancia_baja, limit)
            else -> getString(R.string.impedancia_correcta, limit)
        }
        verdict.setTextColor(ContextCompat.getColor(this, if (tooLow) R.color.error else R.color.led_green))
    }

    private companion object {
        const val STATE_SPEAKERS = "speakers"
        val COMMON_OHMS = listOf(2, 4, 6, 8, 16)
    }
}
