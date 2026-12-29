package com.example.soundguytoolkit

import android.Manifest.permission.RECORD_AUDIO
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import java.util.concurrent.atomic.AtomicBoolean

class SonometroActivity : AppCompatActivity() {

    private lateinit var levelText: TextView
    private lateinit var unitText: TextView
    private lateinit var peakText: TextView
    private lateinit var ladder: LevelLadderView
    private lateinit var measureButton: MaterialButton
    private lateinit var calibrationText: TextView

    private var calibrationOffset = 0.0

    /** Última lectura sin calibrar de la medición en curso; null si no se mide o no hay señal. */
    private var lastReading: LevelMeter.Reading? = null

    /** Señal de la medición en curso. Cada una tiene la suya para que dos hilos no se mezclen. */
    private var session: AtomicBoolean? = null

    private var lastTextUpdate = 0L

    @Volatile private var useAWeighting = false
    @Volatile private var useSlowTime = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sonometro)

        levelText = findViewById(R.id.result_text_view)
        unitText = findViewById(R.id.tv_unit)
        peakText = findViewById(R.id.tv_peak)
        ladder = findViewById(R.id.level_ladder)
        measureButton = findViewById(R.id.btn_measure)
        calibrationText = findViewById(R.id.tv_calibration)

        calibrationOffset = prefs().getFloat(PREF_CALIBRATION_OFFSET, 0.0f).toDouble()
        showCalibrationState()

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        measureButton.setOnClickListener {
            if (session == null) startMeasuring() else stopMeasuring()
        }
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

    override fun onStop() {
        super.onStop()
        stopMeasuring()
    }

    private fun startMeasuring() {
        if (ContextCompat.checkSelfPermission(this, RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(RECORD_AUDIO), REQUEST_RECORD_AUDIO)
            return
        }
        if (session != null) return

        val active = AtomicBoolean(true)
        session = active
        clearReading()
        measureButton.setText(R.string.detener)
        // Si la pantalla se apagara, la medición se detendría
        measureButton.keepScreenOn = true
        Thread { measureLoop(active) }.start()
    }

    private fun stopMeasuring() {
        session?.set(false)
        session = null
        lastReading = null
        measureButton.setText(R.string.medir)
        measureButton.keepScreenOn = false
    }

    @SuppressLint("MissingPermission")
    private fun measureLoop(active: AtomicBoolean) {
        val bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (bufferSize <= 0) return reportMicrophoneError(active)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC, SAMPLE_RATE, CHANNEL, ENCODING, bufferSize
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return reportMicrophoneError(active)
        }

        try {
            recorder.startRecording()
            val buffer = ShortArray(bufferSize / 2)
            var meterIsA = useAWeighting
            var meter = createMeter(meterIsA)

            while (active.get()) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read < 0) {
                    reportMicrophoneError(active)
                    break
                }
                if (useAWeighting != meterIsA) {
                    meterIsA = !meterIsA
                    meter = createMeter(meterIsA)
                }
                val tau = if (useSlowTime) LevelMeter.TAU_SLOW else LevelMeter.TAU_FAST
                val reading = meter.process(buffer, read, tau)
                runOnUiThread {
                    if (active.get() && meterIsA == useAWeighting) {
                        if (reading != null) showReading(reading) else clearReading()
                    }
                }
            }
            recorder.stop()
        } catch (e: IllegalStateException) {
            reportMicrophoneError(active)
        } finally {
            recorder.release()
        }
    }

    private fun createMeter(aWeighting: Boolean) = LevelMeter(
        SAMPLE_RATE,
        if (aWeighting) WeightingFilter.a(SAMPLE_RATE) else WeightingFilter.c(SAMPLE_RATE)
    )

    private fun reportMicrophoneError(active: AtomicBoolean) = runOnUiThread {
        if (active.get()) {
            stopMeasuring()
            notify(R.string.microfono_error)
        }
    }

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
        val rawLevel = lastReading?.level ?: return notify(
            if (session == null) R.string.calibrar_sin_medir else R.string.sin_senal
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
        prefs().edit().putFloat(PREF_CALIBRATION_OFFSET, offset.toFloat()).apply()
        calibrationOffset = offset
        showCalibrationState()
        notify(R.string.calibracion_guardada)
    }

    private fun showCalibrationState() {
        calibrationText.text = if (prefs().contains(PREF_CALIBRATION_OFFSET)) {
            getString(R.string.calibrado, calibrationOffset)
        } else {
            getString(R.string.sin_calibrar)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_RECORD_AUDIO || grantResults.isEmpty()) return
        if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startMeasuring()
        } else {
            notify(R.string.microfono_sin_permiso)
        }
    }

    private fun weightingName() = getString(if (useAWeighting) R.string.dba else R.string.dbc)

    private fun prefs() = getSharedPreferences("SoundGuyPrefs", MODE_PRIVATE)

    /** Aviso por encima del botón de medir, para no taparlo. */
    private fun notify(message: Int) =
        Snackbar.make(measureButton, message, Snackbar.LENGTH_LONG).setAnchorView(measureButton).show()

    private companion object {
        const val REQUEST_RECORD_AUDIO = 1
        const val SAMPLE_RATE = 44100
        const val TEXT_INTERVAL_MS = 200L
        val REFERENCE_RANGE = 20.0..140.0
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT

        // La clave antigua, "calibration_offset", se midió con filtros A/C erróneos y ya no es válida.
        const val PREF_CALIBRATION_OFFSET = "calibration_offset_v2"
    }
}
