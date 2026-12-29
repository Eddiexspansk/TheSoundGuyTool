package com.example.soundguytoolkit

import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.textfield.TextInputLayout

class DipswitchActivity : AppCompatActivity() {

    private lateinit var switches: List<DipSwitch>
    private lateinit var field: TextInputLayout
    private lateinit var input: EditText
    private lateinit var summary: TextView

    // Evita que el campo y los interruptores se actualicen en bucle
    private var syncing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dipswitch)

        switches = findViewById<LinearLayout>(R.id.dip_row).children.filterIsInstance<DipSwitch>().toList()
        field = findViewById(R.id.til_dmx)
        input = findViewById(R.id.et_dmx_number)
        summary = findViewById(R.id.tv_valor_dmx)

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        switches.forEachIndexed { index, switch ->
            switch.position = index
            switch.setOnCheckedChangeListener { _, _ -> sync { onSwitchesChanged() } }
        }
        input.doAfterTextChanged { sync { onAddressTyped() } }

        // Desde el patch se llega con la dirección del foco ya puesta
        val address = intent.getIntExtra(EXTRA_ADDRESS, -1)
        if (savedInstanceState == null && address >= 0) input.setText(address.toString())
    }

    private fun sync(action: () -> Unit) {
        if (syncing) return
        syncing = true
        action()
        syncing = false
        updateSummary()
    }

    private fun onSwitchesChanged() {
        val address = switches.filter { it.isChecked }.sumOf { 1 shl it.position }
        input.setText(address.toString())
        input.setSelection(input.text.length)
        field.error = null
    }

    private fun onAddressTyped() {
        val text = input.text.toString()
        val address = if (text.isEmpty()) 0 else text.toIntOrNull()
        val valid = address != null && address in 0..MAX_ADDRESS
        field.error = if (valid) null else getString(R.string.dmx_error)
        // Con una dirección no válida se bajan todos, para no indicar una configuración errónea
        val bits = if (valid) address!! else 0
        for (switch in switches) switch.isChecked = bits and (1 shl switch.position) != 0
    }

    private fun updateSummary() {
        val on = switches.filter { it.isChecked }.map { it.position + 1 }
        summary.text = when {
            field.error != null -> getString(R.string.sin_lectura)
            on.isEmpty() -> getString(R.string.dmx_ninguno)
            else -> getString(R.string.dmx_activos, on.joinToString(", "))
        }
    }

    companion object {
        const val EXTRA_ADDRESS = "address"
        const val MAX_ADDRESS = 511
    }
}
