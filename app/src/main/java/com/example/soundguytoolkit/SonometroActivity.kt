package com.example.soundguytoolkit

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout

class SonometroActivity : MicActivity() {

    private lateinit var levelText: TextView
    private lateinit var unitText: TextView
    private lateinit var peakText: TextView
    private lateinit var ladder: LevelLadderView
    private lateinit var calibrationText: TextView

    private lateinit var calibration: Calibration
    private var calibrationOffset = 0.0

    /** Última lectura sin calibrar de la medición en curso; null si no se mide o no hay señal. */
    private var lastReading: LevelMeter.Reading? = null
    private var lastTextUpdate = 0L

    @Volatile private var useAWeighting = false
    @Volatile private var useSlowTime = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sonometro)
        setUpMeasureButton()

        levelText = findViewById(R.id.result_text_view)
        unitText = findViewById(R.id.tv_unit)
        peakText = findViewById(R.id.tv_peak)
        ladder = findViewById(R.id.level_ladder)
        calibrationText = findViewById(R.id.tv_calibration)

        calibration = Calibration(this)
        calibrationOffset = calibration.offset
        showCalibrationState()

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.btn_calibrate).setOnClickListener { showCalibrationDialog() }

        findViewById<MaterialButtonToggleGroup>(R.id.toggle_weighting)
            .addOnButtonCheckedListener { _, checkedId, isChecked ->
                if (isChecked) {
                    useAWeighting = checkedId == R.id.btn_dba
                    unitText.text = weightingName()
                    clearReading()
                }
            }
        findViewById<MaterialButtonToggleGroup>(R.id.toggle_time_weighting)
            .addOnButtonCheckedListener { _, checkedId, isChecked ->
                if (isChecked) useSlowTime = checkedId == R.id.btn_slow
            }
    }

    override fun onMeasuringStarted() = clearReading()

    override fun onMeasuringStopped() {
        lastReading = null
    }

    override fun createProcessor(): (ShortArray, Int) -> (() -> Unit)? {
        var meterIsA = useAWeighting
        var meter = createMeter(meterIsA)
        return { buffer, count ->
            if (useAWeighting != meterIsA) {
                meterIsA = !meterIsA
                meter = createMeter(meterIsA)
            }
            val weighting = meterIsA
            val tau = if (useSlowTime) LevelMeter.TAU_SLOW else LevelMeter.TAU_FAST
            val reading = meter.process(buffer, count, tau);
            {
                if (weighting == useAWeighting) {
                    if (reading != null) showReading(reading) else clearReading()
                }
            }
        }
    }

    private fun createMeter(aWeighting: Boolean) = LevelMeter(
        SAMPLE_RATE,
        if (aWeighting) WeightingFilter.a(SAMPLE_RATE) else WeightingFilter.c(SAMPLE_RATE)
    )

    private fun showReading(reading: LevelMeter.Reading) {
        lastReading = reading
        val level = reading.level + calibrationOffset
        val peak = reading.peak + calibrationOffset
        ladder.setLevels(level, peak)

        // Los números cambian más despacio que la columna para que se puedan leer
        val now = SystemClock.uptimeMillis()
        if (now - lastTextUpdate >= TEXT_INTERVAL_MS) {
            lastTextUpdate = now
            levelText.text = getString(R.string.nivel, level)
            peakText.text = getString(R.string.pico, peak)
        }
    }

    private fun clearReading() {
        lastReading = null
        lastTextUpdate = 0L
        levelText.setText(R.string.sin_lectura)
        peakText.setText(R.string.pico_vacio)
        ladder.clear()
    }

    private fun showCalibrationDialog() {
        // Se calibra con el nivel de este instante, que es el que ve el usuario en el mensaje
        val rawLevel = lastReading?.level ?: return showMessage(
            if (isMeasuring) R.string.sin_senal else R.string.calibrar_sin_medir
        )
        val view = layoutInflater.inflate(R.layout.dialog_calibration, null)
        val field = view.findViewById<TextInputLayout>(R.id.til_reference)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.calibrar_titulo, weightingName()))
            .setMessage(
                getString(R.string.calibrar_mensaje, weightingName(), rawLevel + calibrationOffset)
            )
            .setView(view)
            .setPositiveButton(R.string.calibrar, null)
            .setNegativeButton(R.string.cancelar, null)
            .show()

        // Así el diálogo no se cierra si el número no es válido
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val reference = field.readDecimal()
            if (reference != null && reference in REFERENCE_RANGE) {
                saveCalibration(reference - rawLevel)
                dialog.dismiss()
            } else {
                field.error = getString(R.string.calibrar_fuera_de_rango)
            }
        }
    }

    private fun saveCalibration(offset: Double) {
        calibration.offset = offset
        calibrationOffset = offset
        showCalibrationState()
        showMessage(R.string.calibracion_guardada)
    }

    private fun showCalibrationState() {
        calibrationText.text = if (calibration.isSet) {
            getString(R.string.calibrado, calibrationOffset)
        } else {
            getString(R.string.sin_calibrar)
        }
    }

    private fun weightingName() = getString(if (useAWeighting) R.string.dba else R.string.dbc)

    private companion object {
        const val TEXT_INTERVAL_MS = 200L
        val REFERENCE_RANGE = 20.0..140.0
    }
}
