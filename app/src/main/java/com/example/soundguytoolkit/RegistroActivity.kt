package com.example.soundguytoolkit

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.AtomicFile
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date

/** Nivel medio durante un evento. El registro se guarda y continúa aunque se cierre la app. */
class RegistroActivity : MicActivity() {

    override val startLabel = R.string.registrar
    override val stopLabel = R.string.pausar

    private lateinit var total: TextView
    private lateinit var duration: TextView
    private lateinit var warning: TextView
    private lateinit var now: TextView
    private lateinit var recent: TextView
    private lateinit var maximum: TextView
    private lateinit var peak: TextView
    private lateinit var chart: LeqChartView
    private lateinit var limitField: TextInputLayout
    private lateinit var actions: View

    private lateinit var calibration: Calibration
    private lateinit var file: AtomicFile
    private var log = LeqLog()
    private var lastTextUpdate = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro)
        setUpMeasureButton()

        total = findViewById(R.id.tv_total)
        duration = findViewById(R.id.tv_duration)
        warning = findViewById(R.id.tv_warning)
        now = stat(R.id.stat_now, R.string.leq_ahora)
        recent = stat(R.id.stat_recent, R.string.leq_15_min)
        maximum = stat(R.id.stat_max, R.string.leq_maximo)
        peak = stat(R.id.stat_peak, R.string.leq_pico)
        chart = findViewById(R.id.chart)
        limitField = findViewById(R.id.til_limit)
        actions = findViewById(R.id.actions)

        calibration = Calibration(this)
        findViewById<View>(R.id.tv_uncalibrated).isVisible = !calibration.isSet
        file = AtomicFile(File(filesDir, "registro.leq"))
        log = load()

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.btn_share).setOnClickListener { share() }
        findViewById<View>(R.id.btn_delete).setOnClickListener { confirmDelete() }

        limitField.editText?.apply {
            setText(prefs().getString(PREF_LIMIT, ""))
            doAfterTextChanged {
                prefs().edit { putString(PREF_LIMIT, it.toString()) }
                showLog()
            }
        }
        showLog()
    }

    override fun onMeasuringStarted() {
        if (log.startedAt == 0L) log.startedAt = System.currentTimeMillis()
        showLog()
    }

    override fun onMeasuringStopped() {
        now.setText(R.string.sin_lectura)
        save()
    }

    override fun createProcessor(): (ShortArray, Int) -> (() -> Unit)? {
        val meter = LeqMeter(SAMPLE_RATE)
        return { buffer, count ->
            val reading = meter.process(buffer, count);
            { onReading(reading) }
        }
    }

    private fun onReading(reading: LeqMeter.Reading) {
        log.add(reading)
        if (reading.seconds.isNotEmpty()) {
            showLog()
            if (log.seconds % SAVE_EVERY_SECONDS == 0) save()
        }
        val time = SystemClock.uptimeMillis()
        if (time - lastTextUpdate >= TEXT_INTERVAL_MS) {
            lastTextUpdate = time
            now.text = format(reading.level)
        }
    }

    private fun showLog() {
        val offset = calibration.offset
        val limit = limitField.readDecimal(positive = true)
        val last = log.last(RECENT_SECONDS)
        val exceeded = limit != null && last != null && last + offset > limit

        total.text = format(log.total())
        duration.text = when {
            log.seconds > 0 -> getString(R.string.leq_duracion, clock(log.seconds))
            isMeasuring -> getString(R.string.espectro_escuchando)
            else -> getString(R.string.leq_vacio)
        }
        recent.text = format(last)
        recent.setTextColor(ContextCompat.getColor(this, if (exceeded) R.color.error else R.color.ink))
        maximum.text = format(log.maxLevel)
        peak.text = format(log.peak)
        warning.isVisible = exceeded
        if (exceeded) {
            // Solo se cambia si es distinto, para que el lector de pantalla no lo repita cada segundo
            val message = getString(R.string.leq_superado, limit)
            if (warning.text.toString() != message) warning.text = message
        }
        val minutes = log.minutes().map { it + offset }
        chart.isVisible = minutes.isNotEmpty()
        chart.show(minutes, limit)
        actions.isVisible = minutes.isNotEmpty()
    }

    private fun share() {
        val offset = calibration.offset
        val text = buildString {
            appendLine(getString(R.string.leq_informe, date(log.startedAt)))
            if (!calibration.isSet) appendLine(getString(R.string.sin_calibrar))
            appendLine(getString(R.string.leq_duracion, clock(log.seconds)))
            appendLine("LAeq: ${format(log.total())}")
            appendLine("LAFmax: ${format(log.maxLevel)}")
            appendLine("LCpeak: ${format(log.peak)}")
            appendLine()
            appendLine(getString(R.string.leq_por_minuto))
            log.minutes().forEachIndexed { i, level ->
                appendLine("${i + 1}\t${getString(R.string.nivel_db, level + offset)}")
            }
        }
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.compartir)))
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.leq_borrar_titulo)
            .setMessage(R.string.leq_borrar_mensaje)
            .setPositiveButton(R.string.borrar) { _, _ ->
                log = LeqLog()
                if (isMeasuring) log.startedAt = System.currentTimeMillis()
                file.delete()
                showLog()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun load(): LeqLog {
        if (!file.baseFile.exists()) return LeqLog()
        return try {
            LeqLog.read(file.openRead())
        } catch (e: IOException) {
            LeqLog()
        } catch (e: IllegalArgumentException) {
            LeqLog()
        }
    }

    private fun save() {
        if (log.seconds == 0) return
        try {
            val output = file.startWrite()
            try {
                log.write(output)
                file.finishWrite(output)
            } catch (e: IOException) {
                file.failWrite(output)
                throw e
            }
        } catch (e: IOException) {
            showMessage(R.string.leq_no_guardado)
        }
    }

    private fun stat(id: Int, label: Int): TextView {
        val view = findViewById<View>(id)
        view.findViewById<TextView>(R.id.tv_label).setText(label)
        return view.findViewById(R.id.tv_value)
    }

    private fun format(level: Double?) =
        level?.let { getString(R.string.nivel_db, it + calibration.offset) } ?: getString(R.string.sin_lectura)

    private fun clock(seconds: Int) =
        "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)

    private fun date(time: Long) =
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(time))

    private fun prefs() = getSharedPreferences("SoundGuyPrefs", MODE_PRIVATE)

    private companion object {
        const val TEXT_INTERVAL_MS = 200L
        const val RECENT_SECONDS = 15 * 60
        const val SAVE_EVERY_SECONDS = 30
        const val PREF_LIMIT = "leq_limit"
    }
}
