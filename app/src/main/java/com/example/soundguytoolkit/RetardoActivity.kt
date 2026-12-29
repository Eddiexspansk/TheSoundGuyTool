package com.example.soundguytoolkit

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputLayout

class RetardoActivity : AppCompatActivity() {

    private lateinit var title: TextView
    private lateinit var result: TextView
    private lateinit var speed: TextView
    private lateinit var mode: MaterialButtonToggleGroup
    private lateinit var distance: TextInputLayout
    private lateinit var time: TextInputLayout
    private lateinit var temperature: TextInputLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_retardo)

        title = findViewById(R.id.tv_title)
        result = findViewById(R.id.tv_result)
        speed = findViewById(R.id.tv_speed)
        mode = findViewById(R.id.toggle_mode)
        distance = findViewById(R.id.til_distance)
        time = findViewById(R.id.til_time)
        temperature = findViewById(R.id.til_temperature)

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        mode.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) update() }
        for (field in listOf(distance, time, temperature)) {
            field.editText?.doAfterTextChanged { update() }
        }
    }

    override fun onResume() {
        super.onResume()
        update()
    }

    private fun update() {
        val toMeters = mode.checkedButtonId == R.id.btn_to_meters
        distance.isVisible = !toMeters
        time.isVisible = toMeters
        title.setText(if (toMeters) R.string.retardo_distancia else R.string.retardo_tiempo)

        val celsius = readTemperature()
        val value = (if (toMeters) time else distance).readDecimal()
        speed.text = celsius?.let { getString(R.string.retardo_velocidad, DelayCalculator.speedOfSound(it)) }.orEmpty()
        result.text = when {
            celsius == null || value == null -> getString(R.string.sin_lectura)
            toMeters -> getString(R.string.metros, DelayCalculator.meters(value, celsius))
            else -> getString(R.string.milisegundos, DelayCalculator.millis(value, celsius))
        }
    }

    private fun readTemperature(): Double? {
        val celsius = temperature.readDecimal() ?: return null
        if (celsius in TEMPERATURES) return celsius
        temperature.error = getString(R.string.retardo_temperatura_error)
        return null
    }

    private companion object {
        val TEMPERATURES = -40.0..60.0
    }
}
