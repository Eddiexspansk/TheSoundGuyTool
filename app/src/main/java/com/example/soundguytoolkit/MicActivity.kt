package com.example.soundguytoolkit

import android.Manifest.permission.RECORD_AUDIO
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Base de las pantallas que miden con el micrófono: permiso, captura y botón de medir.
 * El micrófono se suelta siempre al salir de la pantalla.
 */
abstract class MicActivity : AppCompatActivity() {

    protected lateinit var measureButton: MaterialButton
        private set

    protected open val startLabel = R.string.medir
    protected open val stopLabel = R.string.detener

    protected val isMeasuring get() = session != null

    /** Señal de la medición en curso. Cada una tiene la suya para que dos hilos no se mezclen. */
    private var session: AtomicBoolean? = null

    /** Se estaba midiendo al ocultarse la pantalla. */
    private var interrupted = false

    /**
     * Crea el procesador de una medición nueva. Recibe cada bloque de audio en segundo plano y
     * devuelve lo que hay que hacer en pantalla con el resultado, o null si aún no hay nada.
     */
    protected abstract fun createProcessor(): (ShortArray, Int) -> (() -> Unit)?

    protected open fun onMeasuringStarted() {}
    protected open fun onMeasuringStopped() {}

    /** Hay que llamarla después de setContentView. */
    protected fun setUpMeasureButton() {
        measureButton = findViewById(R.id.btn_measure)
        measureButton.setText(startLabel)
        measureButton.setOnClickListener { if (isMeasuring) stopMeasuring() else startMeasuring() }
    }

    override fun onStop() {
        super.onStop()
        interrupted = isMeasuring
        stopMeasuring()
    }

    // Al girar el móvil la pantalla se crea de nuevo: si se estaba midiendo, sigue midiendo
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Según la versión de Android, esto llega antes o después de onStop
        outState.putBoolean(STATE_MEASURING, isChangingConfigurations && (isMeasuring || interrupted))
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        if (savedInstanceState.getBoolean(STATE_MEASURING)) startMeasuring()
    }

    private fun startMeasuring() {
        if (ContextCompat.checkSelfPermission(this, RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(RECORD_AUDIO), REQUEST_RECORD_AUDIO)
            return
        }
        if (isMeasuring) return

        val active = AtomicBoolean(true)
        session = active
        measureButton.setText(stopLabel)
        // Si la pantalla se apagara, la medición se detendría
        measureButton.keepScreenOn = true
        onMeasuringStarted()
        Thread { measureLoop(active) }.start()
    }

    private fun stopMeasuring() {
        val active = session ?: return
        active.set(false)
        session = null
        measureButton.setText(startLabel)
        measureButton.keepScreenOn = false
        onMeasuringStopped()
    }

    @SuppressLint("MissingPermission")
    private fun measureLoop(active: AtomicBoolean) {
        val bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (bufferSize <= 0) return reportMicrophoneError(active)

        // El margen extra evita perder audio si el móvil va cargado
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC, SAMPLE_RATE, CHANNEL, ENCODING, bufferSize * 4
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return reportMicrophoneError(active)
        }

        try {
            val process = createProcessor()
            val buffer = ShortArray(bufferSize / 2)
            recorder.startRecording()
            while (active.get()) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read < 0) {
                    reportMicrophoneError(active)
                    break
                }
                val show = process(buffer, read) ?: continue
                runOnUiThread { if (active.get()) show() }
            }
            recorder.stop()
        } catch (e: IllegalStateException) {
            reportMicrophoneError(active)
        } finally {
            recorder.release()
        }
    }

    private fun reportMicrophoneError(active: AtomicBoolean) = runOnUiThread {
        if (active.get()) {
            stopMeasuring()
            showMessage(R.string.microfono_error)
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
            showMessage(R.string.microfono_sin_permiso)
        }
    }

    /** Aviso por encima del botón de medir, para no taparlo. */
    protected fun showMessage(message: Int) =
        Snackbar.make(measureButton, message, Snackbar.LENGTH_LONG).setAnchorView(measureButton).show()

    protected companion object {
        const val SAMPLE_RATE = 44100
        private const val STATE_MEASURING = "measuring"
        private const val REQUEST_RECORD_AUDIO = 1
        private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
}
