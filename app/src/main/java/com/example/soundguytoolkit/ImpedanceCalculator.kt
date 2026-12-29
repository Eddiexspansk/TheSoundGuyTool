package com.example.soundguytoolkit

/** Impedancia nominal total de varias cajas conectadas a un mismo canal de amplificador. */
object ImpedanceCalculator {

    fun parallel(ohms: List<Double>): Double {
        require(ohms.isNotEmpty() && ohms.all { it > 0 }) { "Cada caja debe tener más de 0 ohmios" }
        return 1 / ohms.sumOf { 1 / it }
    }

    fun series(ohms: List<Double>): Double {
        require(ohms.isNotEmpty() && ohms.all { it > 0 }) { "Cada caja debe tener más de 0 ohmios" }
        return ohms.sum()
    }
}
