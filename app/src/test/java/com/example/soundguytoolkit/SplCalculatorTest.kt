package com.example.soundguytoolkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SplCalculatorTest {

    @Test
    fun `a 1 metro no hay atenuacion`() =
        assertEquals(130.0, SplCalculator.active(130.0, 1.0), 0.001)

    @Test
    fun `doblar la distancia baja 6 dB`() =
        assertEquals(123.98, SplCalculator.active(130.0, 2.0), 0.01)

    @Test
    fun `a 10 metros baja 20 dB`() =
        assertEquals(110.0, SplCalculator.active(130.0, 10.0), 0.001)

    @Test
    fun `sistema pasivo con sensibilidad decimal`() =
        assertEquals(97.5, SplCalculator.passive(87.5, 1000.0, 10.0), 0.001)

    @Test
    fun `rechaza distancia y potencia cero`() {
        assertThrows(IllegalArgumentException::class.java) { SplCalculator.active(130.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { SplCalculator.passive(90.0, 0.0, 1.0) }
    }
}
