package com.example.soundguytoolkit

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max

/**
 * Calcula el nivel con ponderación temporal y el pico real de una señal de 16 bits.
 *
 * Los dos valores están sin calibrar: la escala completa equivale a [FULL_SCALE_DB].
 */
class LevelMeter(private val sampleRate: Int, private val filter: WeightingFilter) {

    class Reading(val level: Double, val peak: Double)

    private var smoothedPower = 0.0
    private var peakAmplitude = 0.0

    // Al arrancar, el filtro responde a la tensión continua del micrófono con un pico falso.
    private var settling = sampleRate / 5

    /**
     * Procesa [count] muestras de [buffer] con la constante de tiempo [tau], en segundos.
     * Devuelve null mientras el filtro se estabiliza o si no llega señal del micrófono.
     */
    fun process(buffer: ShortArray, count: Int, tau: Double): Reading? {
        var sumSquare = 0.0
        var used = 0
        for (i in 0 until count) {
            val sample = filter.process(buffer[i] / 32768.0)
            if (settling > 0) {
                settling--
                continue
            }
            sumSquare += sample * sample
            peakAmplitude = max(peakAmplitude, abs(sample))
            used++
        }
        if (used == 0) return null

        val power = sumSquare / used
        smoothedPower = if (smoothedPower == 0.0) {
            power
        } else {
            val alpha = 1.0 - exp(-used.toDouble() / sampleRate / tau)
            alpha * power + (1.0 - alpha) * smoothedPower
        }

        // Por debajo de 0 dB ya no hay ni ruido de 16 bits: el micrófono está silenciado
        val level = 10.0 * log10(smoothedPower) + FULL_SCALE_DB
        if (level < 0.0) return null
        return Reading(level, peak = 20.0 * log10(peakAmplitude) + FULL_SCALE_DB)
    }

    companion object {
        const val FULL_SCALE_DB = 100.0
        const val TAU_FAST = 0.125
        const val TAU_SLOW = 1.0
    }
}
