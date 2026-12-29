package com.example.soundguytoolkit

import kotlin.math.sqrt

/** Tiempo que tarda el sonido en recorrer una distancia, según la temperatura del aire. */
object DelayCalculator {

    const val ABSOLUTE_ZERO = -273.15

    /** Velocidad del sonido en m/s con el aire a [celsius] grados. */
    fun speedOfSound(celsius: Double): Double {
        require(celsius > ABSOLUTE_ZERO) { "Temperatura imposible" }
        return 331.3 * sqrt(1 + celsius / 273.15)
    }

    fun millis(meters: Double, celsius: Double) = meters / speedOfSound(celsius) * 1000

    fun meters(millis: Double, celsius: Double) = millis / 1000 * speedOfSound(celsius)
}
