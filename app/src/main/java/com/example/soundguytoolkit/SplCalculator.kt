package com.example.soundguytoolkit

import kotlin.math.log10

/** Nivel de presión sonora en campo libre: baja 6 dB cada vez que se dobla la distancia. */
object SplCalculator {

    /** [splAt1m] en dB a 1 m y [distance] en metros. */
    fun active(splAt1m: Double, distance: Double): Double {
        require(distance > 0) { "La distancia debe ser mayor que 0" }
        return splAt1m - 20 * log10(distance)
    }

    /** [sensitivity] en dB a 1 W y 1 m, [power] en vatios y [distance] en metros. */
    fun passive(sensitivity: Double, power: Double, distance: Double): Double {
        require(power > 0) { "La potencia debe ser mayor que 0" }
        return active(sensitivity + 10 * log10(power), distance)
    }
}
