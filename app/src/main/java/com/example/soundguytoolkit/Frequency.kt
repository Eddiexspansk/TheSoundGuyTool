package com.example.soundguytoolkit

import android.content.Context

/** Frecuencias nominales de los tercios de octava, tal como aparecen en un ecualizador gráfico. */
val NOMINAL_BANDS = doubleArrayOf(
    20.0, 25.0, 31.5, 40.0, 50.0, 63.0, 80.0, 100.0, 125.0, 160.0, 200.0, 250.0, 315.0, 400.0, 500.0,
    630.0, 800.0, 1000.0, 1250.0, 1600.0, 2000.0, 2500.0, 3150.0, 4000.0, 5000.0, 6300.0, 8000.0,
    10000.0, 12500.0, 16000.0, 20000.0
)

fun Context.formatFrequency(hz: Double): String =
    if (hz < 1000) getString(R.string.hercios, hz) else getString(R.string.kilohercios, hz / 1000)

/** Nombre corto de una banda: "31.5", "250", "2.5k". */
fun bandLabel(hz: Double): String {
    val value = if (hz < 1000) hz else hz / 1000
    val text = if (value % 1 == 0.0) value.toInt().toString() else value.toString()
    return if (hz < 1000) text else text + "k"
}
