package com.example.soundguytoolkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/**
 * Compara los filtros con las ponderaciones y los límites de aceptación
 * de clase 1 de IEC 61672-1:2013 (tabla 3), haciendo pasar tonos puros por process().
 */
class WeightingFilterTest {

    /** Banda de tercio de octava: [n] es el índice respecto a 1 kHz; niveles y límites en dB. */
    private class Band(val n: Int, val a: Double, val c: Double, val plus: Double, val minus: Double) {
        val hz = 1000.0 * 10.0.pow(n / 10.0)
    }

    private val bands = listOf(
        Band(-17, -50.5, -6.2, 2.0, 2.0),  // 20 Hz
        Band(-16, -44.7, -4.4, 2.0, 1.5),
        Band(-15, -39.4, -3.0, 1.5, 1.5),  // 31,5 Hz
        Band(-14, -34.6, -2.0, 1.0, 1.0),
        Band(-13, -30.2, -1.3, 1.0, 1.0),
        Band(-12, -26.2, -0.8, 1.0, 1.0),  // 63 Hz
        Band(-11, -22.5, -0.5, 1.0, 1.0),
        Band(-10, -19.1, -0.3, 1.0, 1.0),
        Band(-9, -16.1, -0.2, 1.0, 1.0),   // 125 Hz
        Band(-8, -13.4, -0.1, 1.0, 1.0),
        Band(-7, -10.9, 0.0, 1.0, 1.0),
        Band(-6, -8.6, 0.0, 1.0, 1.0),     // 250 Hz
        Band(-5, -6.6, 0.0, 1.0, 1.0),
        Band(-4, -4.8, 0.0, 1.0, 1.0),
        Band(-3, -3.2, 0.0, 1.0, 1.0),     // 500 Hz
        Band(-2, -1.9, 0.0, 1.0, 1.0),
        Band(-1, -0.8, 0.0, 1.0, 1.0),
        Band(0, 0.0, 0.0, 0.7, 0.7),       // 1 kHz
        Band(1, 0.6, 0.0, 1.0, 1.0),
        Band(2, 1.0, -0.1, 1.0, 1.0),
        Band(3, 1.2, -0.2, 1.0, 1.0),      // 2 kHz
        Band(4, 1.3, -0.3, 1.0, 1.0),
        Band(5, 1.2, -0.5, 1.0, 1.0),
        Band(6, 1.0, -0.8, 1.0, 1.0),      // 4 kHz
        Band(7, 0.5, -1.3, 1.5, 1.5),
        Band(8, -0.1, -2.0, 1.5, 2.0),
        Band(9, -1.1, -3.0, 1.5, 2.5),     // 8 kHz
        Band(10, -2.5, -4.4, 2.0, 3.0),
        Band(11, -4.3, -6.2, 2.0, 5.0),
        Band(12, -6.6, -8.5, 2.5, 16.0)    // 16 kHz
    )

    @Test
    fun `la curva A cumple la clase 1`() = assertCurve("A", { it.a }, WeightingFilter::a)

    @Test
    fun `la curva C cumple la clase 1`() = assertCurve("C", { it.c }, WeightingFilter::c)

    @Test
    fun `A y C marcan lo mismo a 1 kHz`() {
        assertEquals(0.0, gainDb(WeightingFilter.a(SAMPLE_RATE), 1000.0), 0.01)
        assertEquals(0.0, gainDb(WeightingFilter.c(SAMPLE_RATE), 1000.0), 0.01)
    }

    private fun assertCurve(name: String, target: (Band) -> Double, create: (Int) -> WeightingFilter) {
        val report = StringBuilder()
        var ok = true
        for (band in bands) {
            val measured = gainDb(create(SAMPLE_RATE), band.hz)
            val error = measured - target(band)
            val pass = error <= band.plus && error >= -band.minus
            ok = ok && pass
            report.append(
                "%s %8.1f Hz: %7.2f dB, norma %6.1f, error %+5.2f %s%n".format(
                    name, band.hz, measured, target(band), error, if (pass) "" else "<-- FUERA"
                )
            )
        }
        println(report)
        assertTrue("Fuera de tolerancia:\n$report", ok)
    }

    /** Ganancia medida con un seno: 1 s para estabilizar el filtro y 1 s de medida. */
    private fun gainDb(filter: WeightingFilter, hz: Double): Double {
        var input = 0.0
        var output = 0.0
        for (i in 0 until 2 * SAMPLE_RATE) {
            val x = sin(2.0 * PI * hz * i / SAMPLE_RATE)
            val y = filter.process(x)
            if (i >= SAMPLE_RATE) {
                input += x * x
                output += y * y
            }
        }
        return 10.0 * log10(output / input)
    }

    private companion object {
        const val SAMPLE_RATE = 44100
    }
}
