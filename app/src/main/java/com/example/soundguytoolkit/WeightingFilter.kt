package com.example.soundguytoolkit

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Filtro de ponderación frecuencial A o C según IEC 61672-1.
 *
 * Los coeficientes se calculan con la transformada bilineal a partir de los polos
 * analógicos de la norma, y la ganancia se ajusta para que sea de 0 dB a 1 kHz.
 */
class WeightingFilter private constructor(
    private val sections: List<Biquad>,
    sampleRate: Int
) {
    private val gain = 1.0 / sections.fold(1.0) { acc, s ->
        acc * s.magnitude(2.0 * PI * REFERENCE_HZ / sampleRate)
    }

    fun process(sample: Double): Double {
        var y = sample * gain
        for (section in sections) y = section.process(y)
        return y
    }

    companion object {
        private const val REFERENCE_HZ = 1000.0

        // Frecuencias de los polos (Hz), IEC 61672-1, anexo E
        private const val F1 = 20.598997
        private const val F2 = 107.65265
        private const val F3 = 737.86223
        private const val F4 = 12194.217

        fun a(sampleRate: Int) = WeightingFilter(
            listOf(
                highPass(F1, F1, sampleRate),
                highPass(F2, F3, sampleRate),
                lowPass(F4, F4, sampleRate)
            ),
            sampleRate
        )

        fun c(sampleRate: Int) = WeightingFilter(
            listOf(
                highPass(F1, F1, sampleRate),
                lowPass(F4, F4, sampleRate)
            ),
            sampleRate
        )

        /** Dos polos reales en [fa] y [fb], con dos ceros en 0 Hz. */
        private fun highPass(fa: Double, fb: Double, sampleRate: Int) =
            section(1.0, -2.0, 1.0, fa, fb, sampleRate)

        /** Dos polos reales en [fa] y [fb], con dos ceros en la frecuencia de Nyquist. */
        private fun lowPass(fa: Double, fb: Double, sampleRate: Int) =
            section(1.0, 2.0, 1.0, fa, fb, sampleRate)

        private fun section(
            b0: Double, b1: Double, b2: Double,
            fa: Double, fb: Double, sampleRate: Int
        ): Biquad {
            val pa = digitalPole(fa, sampleRate)
            val pb = digitalPole(fb, sampleRate)
            return Biquad(b0, b1, b2, -(pa + pb), pa * pb)
        }

        private fun digitalPole(f: Double, sampleRate: Int): Double {
            val k = 2.0 * sampleRate
            val w = 2.0 * PI * f
            return (k - w) / (k + w)
        }
    }

    private class Biquad(
        private val b0: Double, private val b1: Double, private val b2: Double,
        private val a1: Double, private val a2: Double
    ) {
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }

        /** Ganancia lineal a la frecuencia angular [w] (radianes por muestra). */
        fun magnitude(w: Double): Double {
            val num = hypot(b0 + b1 * cos(w) + b2 * cos(2 * w), b1 * sin(w) + b2 * sin(2 * w))
            val den = hypot(1.0 + a1 * cos(w) + a2 * cos(2 * w), a1 * sin(w) + a2 * sin(2 * w))
            return num / den
        }
    }
}
