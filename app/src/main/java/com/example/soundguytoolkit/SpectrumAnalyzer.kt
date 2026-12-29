package com.example.soundguytoolkit

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Nivel por tercios de octava, de 20 Hz a 20 kHz, y frecuencia más fuerte de la señal.
 * Los niveles están sin calibrar, en la misma escala que [LevelMeter].
 */
class SpectrumAnalyzer(private val sampleRate: Int) {

    class Spectrum(val bands: DoubleArray, val dominantHz: Double, val dominantLevel: Double)

    private val fft = Fft(SIZE)
    private val window = DoubleArray(SIZE) { 0.5 - 0.5 * cos(2 * PI * it / SIZE) }
    private val scale = 2.0 / (SIZE * window.sumOf { it * it })
    private val binHz = sampleRate.toDouble() / SIZE

    private val ring = DoubleArray(SIZE)
    private var position = 0
    private var pending = SIZE // la primera vez hay que llenar la ventana entera

    private val re = DoubleArray(SIZE)
    private val im = DoubleArray(SIZE)
    private val average = DoubleArray(SIZE / 2)
    private var hasAverage = false

    /** Devuelve un espectro cuando hay datos nuevos suficientes; null si aún no. */
    fun process(buffer: ShortArray, count: Int, tau: Double): Spectrum? {
        var updated = false
        for (i in 0 until count) {
            ring[position] = buffer[i] / 32768.0
            position = (position + 1) % SIZE
            if (--pending == 0) {
                pending = HOP
                analyze(tau)
                updated = true
            }
        }
        return if (updated) spectrum() else null
    }

    private fun analyze(tau: Double) {
        for (i in 0 until SIZE) {
            re[i] = ring[(position + i) % SIZE] * window[i]
            im[i] = 0.0
        }
        fft.transform(re, im)
        val alpha = if (hasAverage) 1.0 - exp(-HOP.toDouble() / sampleRate / tau) else 1.0
        for (k in average.indices) {
            val power = (re[k] * re[k] + im[k] * im[k]) * scale
            average[k] += alpha * (power - average[k])
        }
        hasAverage = true
    }

    private fun spectrum(): Spectrum {
        val bands = DoubleArray(BAND_COUNT) { band ->
            val center = centerOf(band)
            decibels(powerBetween(center / BAND_EDGE, center * BAND_EDGE))
        }

        val first = (LOWEST_HZ / binHz).toInt()
        var peak = first
        for (k in first until average.size - 1) if (average[k] > average[peak]) peak = k
        // Interpola entre líneas para afinar más que la resolución de la transformada
        val left = decibels(average[peak - 1])
        val middle = decibels(average[peak])
        val right = decibels(average[peak + 1])
        val curve = left - 2 * middle + right
        val shift = if (curve < 0) (0.5 * (left - right) / curve).coerceIn(-0.5, 0.5) else 0.0
        val level = decibels(powerBetween((peak - 3) * binHz, (peak + 3) * binHz))
        return Spectrum(bands, (peak + shift) * binHz, level)
    }

    /** Suma la energía entre dos frecuencias, repartiendo las líneas que caen en el borde. */
    private fun powerBetween(from: Double, to: Double): Double {
        val low = from / binHz
        val high = to / binHz
        var sum = 0.0
        for (k in max(0, floor(low + 0.5).toInt())..min(average.size - 1, floor(high + 0.5).toInt())) {
            val covered = min(high, k + 0.5) - max(low, k - 0.5)
            if (covered > 0) sum += average[k] * covered
        }
        return sum
    }

    private fun decibels(power: Double) =
        10 * log10(max(power, 1e-20)) + LevelMeter.FULL_SCALE_DB

    companion object {
        const val BAND_COUNT = 31
        private const val SIZE = 16384
        private const val HOP = 4096
        private const val LOWEST_HZ = 20.0
        private val BAND_EDGE = 10.0.pow(0.05)

        /** Frecuencia central exacta de la banda: la 0 es 20 Hz y la 17 es 1 kHz. */
        fun centerOf(band: Int) = 1000.0 * 10.0.pow((band - 17) / 10.0)
    }
}
