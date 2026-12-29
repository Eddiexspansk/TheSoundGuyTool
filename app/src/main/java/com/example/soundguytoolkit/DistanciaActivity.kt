package com.example.soundguytoolkit

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputLayout

class DistanciaActivity : AppCompatActivity() {

    private lateinit var result: TextView
    private lateinit var type: MaterialButtonToggleGroup
    private lateinit var spl: TextInputLayout
    private lateinit var sensitivity: TextInputLayout
    private lateinit var power: TextInputLayout
    private lateinit var distance: TextInputLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_distancia)

        result = findViewById(R.id.tv_result)
        type = findViewById(R.id.toggle_type)
        spl = findViewById(R.id.til_spl)
        sensitivity = findViewById(R.id.til_sensitivity)
        power = findViewById(R.id.til_power)
        distance = findViewById(R.id.til_distance)

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        type.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) update() }
        for (field in listOf(spl, sensitivity, power, distance)) {
            field.editText?.doAfterTextChanged { update() }
        }
    }

    override fun onResume() {
        super.onResume()
        update()
    }

    private fun update() {
        val passive = type.checkedButtonId == R.id.btn_passive
        spl.isVisible = !passive
        sensitivity.isVisible = passive
        power.isVisible = passive

        val meters = distance.readDecimal(positive = true)
        val level = if (passive) {
            val db = sensitivity.readDecimal()
            val watts = power.readDecimal(positive = true)
            if (db != null && watts != null && meters != null) {
                SplCalculator.passive(db, watts, meters)
            } else null
        } else {
            val db = spl.readDecimal()
            if (db != null && meters != null) SplCalculator.active(db, meters) else null
        }
        result.text = level?.let { getString(R.string.nivel_db, it) } ?: getString(R.string.sin_lectura)
    }
}
