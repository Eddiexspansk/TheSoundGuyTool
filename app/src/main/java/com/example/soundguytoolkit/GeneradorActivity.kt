package com.example.soundguytoolkit

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.slider.Slider
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

class GeneradorActivity : AppCompatActivity() {

    private lateinit var readout: TextView
    private lateinit var type: MaterialButtonToggleGroup
    private lateinit var frequencyField: TextInputLayout
    private lateinit var frequencySlider: Slider
    private lateinit var levelText: TextView
    private lateinit var levelSlider: Slider
    private lateinit var playButton: MaterialButton

    /** Cada reproducción tiene su generador y su señal: la anterior puede seguir apagándose. */
    private var generator = SignalGenerator(SAMPLE_RATE)
    private var session: AtomicBoolean? = null

    private var toneHz = 1000.0
    private var syncing = false
    @Volatile private var gain = 0.0

    private val refresh = object : Runnable {
        override fun run() {
            showReadout()
            if (session != null) readout.postDelayed(this, REFRESH_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_generador)
        volumeControlStream = AudioManager.STREAM_MUSIC

        readout = findViewById(R.id.tv_readout)
        type = findViewById(R.id.toggle_type)
        frequencyField = findViewById(R.id.til_frequency)
        frequencySlider = findViewById(R.id.slider_frequency)
        levelText = findViewById(R.id.tv_level)
        levelSlider = findViewById(R.id.slider_level)
        playButton = findViewById(R.id.btn_play)

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        playButton.setOnClickListener { if (session == null) play() else stop() }
        type.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) showType() }

        frequencySlider.setLabelFormatter { formatFrequency(sliderToHz(it)) }
        frequencySlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) sync {
                toneHz = roundFrequency(sliderToHz(value))
                frequencyField.editText?.setText(getString(R.string.sin_decimales, toneHz))
                frequencyField.error = null
            }
        }
        frequencyField.editText?.doAfterTextChanged { sync { onFrequencyTyped() } }

        levelSlider.setLabelFormatter { getString(R.string.generador_db, it) }
        levelSlider.addOnChangeListener { _, _, _ -> showLevel() }
        showLevel()
    }

    override fun onResume() {
        super.onResume()
        frequencySlider.value = hzToSlider(toneHz)
        showType()
        showLevel()
    }

    override fun onStop() {
        super.onStop()
        stop()
    }

    private fun sync(action: () -> Unit) {
        if (syncing) return
        syncing = true
        action()
        syncing = false
        generator.toneHz = toneHz
        showReadout()
    }

    private fun onFrequencyTyped() {
        val hz = frequencyField.readDecimal() ?: return
        if (hz in SignalGenerator.MIN_HZ..SignalGenerator.MAX_HZ) {
            toneHz = hz
            frequencySlider.value = hzToSlider(hz)
        } else {
            frequencyField.error = getString(R.string.generador_rango)
        }
    }

    private fun showType() {
        val selected = selectedType()
        if (selected == SignalGenerator.Type.SWEEP && generator.type != selected) generator.restart()
        generator.type = selected
        frequencyField.isVisible = selected == SignalGenerator.Type.TONE
        frequencySlider.isVisible = selected == SignalGenerator.Type.TONE
        showReadout()
    }

    private fun selectedType() = when (type.checkedButtonId) {
        R.id.btn_tone -> SignalGenerator.Type.TONE
        R.id.btn_sweep -> SignalGenerator.Type.SWEEP
        else -> SignalGenerator.Type.PINK_NOISE
    }

    private fun showReadout() {
        readout.text = when (generator.type) {
            SignalGenerator.Type.PINK_NOISE -> getString(R.string.generador_rosa)
            SignalGenerator.Type.TONE -> formatFrequency(toneHz)
            SignalGenerator.Type.SWEEP -> formatFrequency(generator.sweepHz)
        }
    }

    private fun showLevel() {
        gain = 10.0.pow(levelSlider.value / 20.0)
        levelText.text = getString(R.string.generador_nivel, levelSlider.value)
    }

    private fun play() {
        val active = AtomicBoolean(true)
        val source = SignalGenerator(SAMPLE_RATE).also {
            it.type = selectedType()
            it.toneHz = toneHz
        }
        session = active
        generator = source
        playButton.setText(R.string.detener)
        playButton.keepScreenOn = true
        Thread { playLoop(source, active) }.start()
        refresh.run()
    }

    private fun stop() {
        session?.set(false)
        session = null
        readout.removeCallbacks(refresh)
        playButton.setText(R.string.reproducir)
        playButton.keepScreenOn = false
    }

    private fun playLoop(source: SignalGenerator, active: AtomicBoolean) {
        val minimum = AudioTrack.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        val bufferSize = max(minimum, BLOCK * 4)
        val track = try {
            AudioTrack(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE).setChannelMask(CHANNEL).setEncoding(ENCODING)
                    .build(),
                bufferSize, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE
            )
        } catch (e: IllegalArgumentException) {
            return reportError(active)
        }

        try {
            track.play()
            val block = ShortArray(BLOCK)
            var current = 0.0
            // Al detener se baja el nivel poco a poco: un corte seco suena como un chasquido
            while (active.get() || current > SILENT_GAIN) {
                val target = if (active.get()) gain else 0.0
                for (i in block.indices) {
                    current += (target - current) * SMOOTHING
                    block[i] = (source.next() * current * Short.MAX_VALUE).toInt().toShort()
                }
                if (track.write(block, 0, block.size) < 0) {
                    reportError(active)
                    break
                }
            }
            // Deja que suene lo que queda en el búfer antes de cerrar
            Thread.sleep(bufferSize / 2 * 1000L / SAMPLE_RATE)
            track.stop()
        } catch (e: IllegalStateException) {
            reportError(active)
        } finally {
            track.release()
        }
    }

    private fun reportError(active: AtomicBoolean) = runOnUiThread {
        if (active.get()) {
            stop()
            Snackbar.make(playButton, R.string.generador_error, Snackbar.LENGTH_LONG)
                .setAnchorView(playButton).show()
        }
    }

    /** El control va de 0 a 1 en escala logarítmica, como se oyen las frecuencias. */
    private fun sliderToHz(value: Float) =
        SignalGenerator.MIN_HZ * (SignalGenerator.MAX_HZ / SignalGenerator.MIN_HZ).pow(value.toDouble())

    private fun hzToSlider(hz: Double) =
        (log10(hz / SignalGenerator.MIN_HZ) / log10(SignalGenerator.MAX_HZ / SignalGenerator.MIN_HZ))
            .toFloat().coerceIn(0f, 1f)

    /** Al arrastrar se engancha a los tercios de octava cercanos y redondea lo demás. */
    private fun roundFrequency(hz: Double): Double {
        NOMINAL_BANDS.firstOrNull { abs(hz / it - 1) < 0.02 && it % 1 == 0.0 }?.let { return it }
        val step = when {
            hz < 200 -> 1.0
            hz < 2000 -> 10.0
            else -> 100.0
        }
        return Math.round(hz / step) * step
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val CHANNEL = AudioFormat.CHANNEL_OUT_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        const val BLOCK = 512
        const val REFRESH_MS = 100L
        const val SMOOTHING = 0.002
        const val SILENT_GAIN = 1e-4
    }
}
