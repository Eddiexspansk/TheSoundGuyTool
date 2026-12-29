package com.example.soundguytoolkit

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import kotlin.math.abs
import kotlin.math.ln

class EspectroActivity : MicActivity() {

    private lateinit var frequency: TextView
    private lateinit var detail: TextView
    private lateinit var chart: SpectrumView

    private var offset = 0.0
    private var lastTextUpdate = 0L

    @Volatile private var useSlowTime = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_espectro)
        setUpMeasureButton()

        frequency = findViewById(R.id.tv_frequency)
        detail = findViewById(R.id.tv_detail)
        chart = findViewById(R.id.spectrum)
        offset = Calibration(this).offset

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.btn_clear_peaks).setOnClickListener { chart.clearPeaks() }
        findViewById<MaterialButtonToggleGroup>(R.id.toggle_time_weighting)
            .addOnButtonCheckedListener { _, checkedId, isChecked ->
                if (isChecked) useSlowTime = checkedId == R.id.btn_slow
            }
    }

    // Al detener, el último espectro se queda en pantalla para poder leerlo con calma
    override fun onMeasuringStarted() {
        chart.clear()
        lastTextUpdate = 0L
        frequency.setText(R.string.sin_lectura)
        detail.setText(R.string.espectro_escuchando)
    }

    override fun createProcessor(): (ShortArray, Int) -> (() -> Unit)? {
        val analyzer = SpectrumAnalyzer(SAMPLE_RATE)
        return { buffer, count ->
            val tau = if (useSlowTime) LevelMeter.TAU_SLOW else LevelMeter.TAU_FAST
            analyzer.process(buffer, count, tau)?.let { spectrum -> { show(spectrum) } }
        }
    }

    private fun show(spectrum: SpectrumAnalyzer.Spectrum) {
        if (spectrum.dominantLevel < SILENCE_DB) {
            chart.clear()
            frequency.setText(R.string.sin_lectura)
            detail.setText(R.string.sin_senal)
            return
        }
        val band = NOMINAL_BANDS.indices.minByOrNull { abs(ln(NOMINAL_BANDS[it] / spectrum.dominantHz)) }!!
        chart.show(DoubleArray(spectrum.bands.size) { spectrum.bands[it] + offset }, band)

        val now = SystemClock.uptimeMillis()
        if (now - lastTextUpdate >= TEXT_INTERVAL_MS) {
            lastTextUpdate = now
            frequency.text = formatFrequency(spectrum.dominantHz)
            detail.text = getString(
                R.string.espectro_detalle, bandLabel(NOMINAL_BANDS[band]), spectrum.bands[band] + offset
            )
        }
    }

    private companion object {
        const val TEXT_INTERVAL_MS = 250L

        /** Muy por debajo del ruido de cualquier micrófono: solo se da si está silenciado. */
        const val SILENCE_DB = -40.0
    }
}
