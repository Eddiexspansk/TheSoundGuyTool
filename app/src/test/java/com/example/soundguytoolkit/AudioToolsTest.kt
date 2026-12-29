package com.example.soundguytoolkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class AudioToolsTest {

    private fun signal(seconds: Double, sample: (Int) -> Double) =
        ShortArray((RATE * seconds).toInt()) { (sample(it) * 32767).roundToInt().toShort() }

    private fun sine(hz: Double, amplitude: Double = 1.0, seconds: Double = 2.0) =
        signal(seconds) { amplitude * sin(2 * PI * hz * it / RATE) }

    private fun analyze(signal: ShortArray, tau: Double = 1.0): SpectrumAnalyzer.Spectrum {
        val analyzer = SpectrumAnalyzer(RATE)
        var last: SpectrumAnalyzer.Spectrum? = null
        for (start in signal.indices step BLOCK) {
            val block = signal.copyOfRange(start, minOf(start + BLOCK, signal.size))
            analyzer.process(block, block.size, tau)?.let { last = it }
        }
        return last!!
    }

    @Test
    fun `un tono cae en su banda con su nivel`() {
        val spectrum = analyze(sine(1000.0))
        assertEquals(96.99, spectrum.bands[17], 0.1)
        assertEquals(96.99, spectrum.dominantLevel, 0.1)
        assertTrue("vecina ${spectrum.bands[19]}", spectrum.bands[19] < 40)
    }

    @Test
    fun `encuentra la frecuencia de un acople`() {
        for (hz in listOf(63.0, 251.3, 2512.7, 6300.0, 12345.0)) {
            assertEquals(hz, analyze(sine(hz, 0.1)).dominantHz, 0.5)
        }
    }

    @Test
    fun `el tono mas fuerte gana`() {
        val spectrum = analyze(signal(2.0) {
            0.3 * sin(2 * PI * 200 * it / RATE) + 0.5 * sin(2 * PI * 3150 * it / RATE)
        })
        assertEquals(3150.0, spectrum.dominantHz, 0.5)
    }

    @Test
    fun `el ruido rosa es plano por tercios y tiene el nivel previsto`() {
        val generator = SignalGenerator(RATE, Random(7))
        val samples = DoubleArray(RATE * 60) { generator.next() }
        val rms = 20 * log10(sqrt(samples.sumOf { it * it } / samples.size))
        assertEquals(SignalGenerator.PINK_RMS_DB, rms, 0.5)
        assertTrue("recorta", samples.count { abs(it) >= 1.0 } < samples.size / 10_000)

        val bands = analyze(signal(60.0) { samples[it] }, tau = 20.0).bands.slice(3..29)
        val mean = bands.average()
        for (band in bands) assertEquals(mean, band, 1.5)
    }

    @Test
    fun `el tono generado tiene la frecuencia pedida`() {
        val generator = SignalGenerator(RATE).apply {
            type = SignalGenerator.Type.TONE
            toneHz = 440.0
        }
        assertEquals(440.0, analyze(signal(2.0) { generator.next() }).dominantHz, 0.2)
    }

    @Test
    fun `el barrido va de 20 Hz a 20 kHz y vuelve a empezar`() {
        val generator = SignalGenerator(RATE).apply { type = SignalGenerator.Type.SWEEP }
        val half = SignalGenerator.SWEEP_SECONDS * RATE / 2
        repeat(half + 1) { generator.next() }
        assertEquals(632.5, generator.sweepHz, 1.0) // mitad en escala logarítmica
        repeat(half - 1) { generator.next() }
        assertEquals(20000.0, generator.sweepHz, 5.0)
        generator.next()
        assertEquals(20.0, generator.sweepHz, 0.1)
    }

    @Test
    fun `el nivel medio de cada segundo de un tono es exacto`() {
        val meter = LeqMeter(RATE)
        val log = LeqLog()
        val tone = sine(1000.0, seconds = 3.5)
        for (start in tone.indices step BLOCK) {
            val block = tone.copyOfRange(start, minOf(start + BLOCK, tone.size))
            log.add(meter.process(block, block.size))
        }
        assertEquals(3, log.seconds)
        assertEquals(96.99, log.total()!!, 0.05)
        assertEquals(96.99, log.maxLevel!!, 0.05)
        assertEquals(100.0, log.peak!!, 0.05)
    }

    @Test
    fun `el silencio digital no entra en el registro`() {
        val reading = LeqMeter(RATE).process(ShortArray(RATE * 3), RATE * 3)
        assertTrue(reading.seconds.isEmpty())
        assertNull(reading.level)
    }

    @Test
    fun `la media es energetica y la ventana solo mira lo ultimo`() {
        val log = LeqLog()
        repeat(600) { log.addSecond(100.0) }
        repeat(600) { log.addSecond(80.0) }
        assertEquals(10 * log10((10.0.pow(10) + 10.0.pow(8)) / 2), log.total()!!, 0.001)
        assertEquals(80.0, log.last(600)!!, 0.001)
        assertEquals(20, log.minutes().size)
        assertEquals(100.0, log.minutes().first(), 0.001)
        assertNull(LeqLog().total())
    }

    @Test
    fun `el registro se guarda y se recupera`() {
        val log = LeqLog()
        log.startedAt = 1_798_551_600_000
        log.add(LeqMeter.Reading(91.0, 104.0, listOf(88.5, 90.25)))
        val bytes = ByteArrayOutputStream().also(log::write).toByteArray()
        val copy = LeqLog.read(ByteArrayInputStream(bytes))
        assertEquals(2, copy.seconds)
        assertEquals(log.startedAt, copy.startedAt)
        assertEquals(log.total()!!, copy.total()!!, 1e-6)
        assertEquals(91.0, copy.maxLevel!!, 1e-9)
        assertEquals(104.0, copy.peak!!, 1e-9)
    }

    private companion object {
        const val RATE = 44100
        const val BLOCK = 1792
    }
}
