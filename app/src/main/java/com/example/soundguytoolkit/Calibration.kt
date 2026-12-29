package com.example.soundguytoolkit

import android.content.Context

/** Corrección en dB que se suma a las lecturas del micrófono. La comparten todas las pantallas. */
class Calibration(context: Context) {

    private val prefs = context.getSharedPreferences("SoundGuyPrefs", Context.MODE_PRIVATE)

    val isSet get() = prefs.contains(KEY)

    var offset: Double
        get() = prefs.getFloat(KEY, 0f).toDouble()
        set(value) = prefs.edit().putFloat(KEY, value.toFloat()).apply()

    private companion object {
        // La clave antigua, "calibration_offset", se midió con filtros A/C erróneos y ya no es válida.
        const val KEY = "calibration_offset_v2"
    }
}
