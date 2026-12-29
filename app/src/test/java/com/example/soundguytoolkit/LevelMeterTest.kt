package com.example.soundguytoolkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class LevelMeterTest {

    private fun meter() = LevelMeter(RATE, WeightingFilter.c(RATE))

    private fun sine(amplitude: Double, seconds: Double) =
        ShortArray((RATE * seconds).toInt()) {
            (amplitude * 32767 * sin(2 * PI * 1000 * it / RATE)).roundToInt().toShort()
        }

    /** Procesa la señal en bloques, como llega del micrófono, y devuelve la última lectura. */
    private fun LevelMeter.feed(signal: ShortArray, tau: Double = LevelMeter.TAU_FAST): LevelMeter.Reading? {
        var last: LevelMeter.Reading? = null
        for (start in signal.indices step BLOCK) {
            val block = signal.copyOfRange(start, minOf(start + BLOCK, signal.size))
            last = process(block, block.size, tau)
        }
        return last
    }

    @Test
    fun `en un tono el pico esta 3 dB por encima del nivel`() {
        val reading = meter().feed(sine(1.0, 2.0))!!
        assertEquals(96.99, reading.level, 0.05)
        assertEquals(100.0, reading.peak, 0.05)
    }

    @Test
    fun `el pico captura un golpe que el nivel suaviza`() {
        val signal = sine(0.01, 2.0)
        for (i in RATE until RATE + 44) signal[i] = 30000 // 1 ms
        val meter = meter()
        val quiet = meter.feed(signal.copyOfRange(0, RATE))!!
        val after = meter.feed(signal.copyOfRange(RATE, signal.size))!!
        assertEquals(60.0, quiet.peak, 0.1)
        assertTrue("pico ${after.peak}", after.peak > 95.0)
        assertTrue("nivel ${after.level}", after.level < 65.0)
    }

    @Test
    fun `la tension continua del arranque no cuenta como pico`() {
        val signal = sine(0.01, 2.0)
        for (i in signal.indices) signal[i] = (signal[i] + 8000).toShort()
        assertEquals(60.0, meter().feed(signal)!!.peak, 0.2)
    }

    @Test
    fun `sin senal no hay lectura`() {
        assertNull(meter().feed(ShortArray(RATE)))
    }

    @Test
    fun `si el micro se silencia a mitad deja de dar lectura`() {
        val meter = meter()
        assertNotNull(meter.feed(sine(0.5, 1.0)))
        assertNull(meter.feed(ShortArray(RATE * 4)))
    }

    @Test
    fun `no da lectura hasta que el filtro se estabiliza`() {
        val meter = meter()
        assertNull(meter.feed(sine(0.5, 0.1)))
        assertNotNull(meter.feed(sine(0.5, 0.5)))
    }

    @Test
    fun `Slow tarda mas que Fast en bajar`() {
        fun levelAfterStop(tau: Double): Double {
            val meter = meter()
            meter.feed(sine(1.0, 6.0), tau)
            return meter.feed(ShortArray(RATE / 2), tau)!!.level
        }
        // Caída teórica tras 0,5 s: 10*log10(e^(-0,5/tau))
        assertEquals(96.99 - 17.37, levelAfterStop(LevelMeter.TAU_FAST), 0.3)
        assertEquals(96.99 - 2.17, levelAfterStop(LevelMeter.TAU_SLOW), 0.3)
    }

    private companion object {
        const val RATE = 44100
        const val BLOCK = 1792
    }
}
