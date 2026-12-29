package com.example.soundguytoolkit

/** Calcula el tempo a partir de los toques del usuario. */
class TapTempo {

    private val taps = ArrayDeque<Long>()

    /** Registra un toque en [timeMs] y devuelve las pulsaciones por minuto, o null si es el primero. */
    fun tap(timeMs: Long): Double? {
        val last = taps.lastOrNull()
        if (last != null && timeMs - last > RESET_MS) taps.clear()
        // Dos toques casi simultáneos son un rebote del dedo
        if (last != null && timeMs - last < BOUNCE_MS) return current()
        taps.addLast(timeMs)
        if (taps.size > MAX_TAPS) taps.removeFirst()
        return current()
    }

    private fun current(): Double? =
        if (taps.size < 2) null else 60_000.0 * (taps.size - 1) / (taps.last() - taps.first())

    private companion object {
        const val RESET_MS = 3000L
        const val BOUNCE_MS = 100L
        const val MAX_TAPS = 9
    }
}

object TempoCalculator {

    const val DOTTED = 1.5
    const val TRIPLET = 2.0 / 3.0

    /** Duración en ms de una figura: [division] es 1 para la redonda, 4 para la negra, etc. */
    fun millis(bpm: Double, division: Int, modifier: Double = 1.0): Double {
        require(bpm > 0) { "El tempo debe ser mayor que 0" }
        return 60_000.0 / bpm * 4 / division * modifier
    }
}
