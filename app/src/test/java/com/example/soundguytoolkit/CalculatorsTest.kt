package com.example.soundguytoolkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CalculatorsTest {

    @Test
    fun `velocidad del sonido a 0 y a 20 grados`() {
        assertEquals(331.3, DelayCalculator.speedOfSound(0.0), 0.01)
        assertEquals(343.2, DelayCalculator.speedOfSound(20.0), 0.1)
    }

    @Test
    fun `retardo de 10 metros y vuelta`() {
        val ms = DelayCalculator.millis(10.0, 20.0)
        assertEquals(29.14, ms, 0.02)
        assertEquals(10.0, DelayCalculator.meters(ms, 20.0), 1e-9)
    }

    @Test
    fun `con calor el sonido llega antes`() =
        assertEquals(-1.65, DelayCalculator.millis(30.0, 35.0) - DelayCalculator.millis(30.0, 23.0), 0.1)

    @Test
    fun `figuras a 120 pulsaciones`() {
        assertEquals(500.0, TempoCalculator.millis(120.0, 4), 1e-9)
        assertEquals(2000.0, TempoCalculator.millis(120.0, 1), 1e-9)
        assertEquals(375.0, TempoCalculator.millis(120.0, 8, TempoCalculator.DOTTED), 1e-9)
        assertEquals(166.67, TempoCalculator.millis(120.0, 8, TempoCalculator.TRIPLET), 0.01)
    }

    @Test
    fun `el tempo promedia los toques`() {
        val tempo = TapTempo()
        assertNull(tempo.tap(1000))
        assertEquals(120.0, tempo.tap(1500)!!, 1e-9)
        tempo.tap(2010)
        assertEquals(120.0, tempo.tap(2500)!!, 1e-9)
    }

    @Test
    fun `una pausa larga empieza un tempo nuevo y un rebote no cuenta`() {
        val tempo = TapTempo()
        tempo.tap(0)
        tempo.tap(500)
        assertNull(tempo.tap(5000))
        assertNull(tempo.tap(5030))
        assertEquals(60.0, tempo.tap(6000)!!, 1e-9)
    }

    @Test
    fun `impedancia en paralelo y en serie`() {
        assertEquals(4.0, ImpedanceCalculator.parallel(listOf(8.0, 8.0)), 1e-9)
        assertEquals(2.667, ImpedanceCalculator.parallel(listOf(8.0, 4.0)), 0.001)
        assertEquals(12.0, ImpedanceCalculator.series(listOf(8.0, 4.0)), 1e-9)
        assertThrows(IllegalArgumentException::class.java) { ImpedanceCalculator.parallel(listOf(8.0, 0.0)) }
    }

    @Test
    fun `patch seguido desde una direccion`() =
        assertEquals(listOf(1, 17, 33), DmxPatch.build(3, 16, 1).map { it.address })

    @Test
    fun `el foco que no cabe pasa al universo siguiente`() {
        val patch = DmxPatch.build(3, 16, 490)
        assertEquals(listOf(490, 1, 17), patch.map { it.address })
        assertEquals(listOf(1, 2, 2), patch.map { it.universe })
        // Justo hasta el canal 512 sí cabe
        assertEquals(1, DmxPatch.build(1, 16, 497).single().universe)
    }

    @Test
    fun `interruptores de una direccion`() {
        assertEquals(listOf(1, 4, 8), DmxPatch.switchesOn(137))
        assertEquals(listOf(10), DmxPatch.switchesOn(512))
    }
}
