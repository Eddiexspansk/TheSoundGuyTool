package com.example.soundguytoolkit

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Genera muestras entre -1 y 1. Los ajustes se pueden cambiar mientras suena. */
class SignalGenerator(private val sampleRate: Int, private val random: Random = Random.Default) {

    enum class Type { PINK_NOISE, TONE, SWEEP }

    @Volatile var type = Type.PINK_NOISE
    @Volatile var toneHz = 1000.0

    /** Frecuencia por la que va el barrido. */
    @Volatile var sweepHz = MIN_HZ
        private set

    private var phase = 0.0
    private var sweepSample = 0
    private val pink = DoubleArray(7)

    fun restart() {
        phase = 0.0
        sweepSample = 0
        sweepHz = MIN_HZ
    }

    fun next(): Double = when (type) {
        Type.PINK_NOISE -> nextPink()
        Type.TONE -> nextSine(toneHz)
        Type.SWEEP -> nextSweep()
    }

    private fun nextSine(hz: Double): Double {
        val value = sin(phase)
        phase += 2 * PI * hz / sampleRate
        if (phase > 2 * PI) phase -= 2 * PI
        return value
    }

    private fun nextSweep(): Double {
        val length = SWEEP_SECONDS * sampleRate
        sweepHz = MIN_HZ * (MAX_HZ / MIN_HZ).pow(sweepSample.toDouble() / length)
        sweepSample = (sweepSample + 1) % length
        return nextSine(sweepHz)
    }

    /** Ruido blanco pasado por el filtro de -3 dB por octava de Paul Kellet. */
    private fun nextPink(): Double {
        val white = random.nextDouble(-1.0, 1.0)
        pink[0] = 0.99886 * pink[0] + white * 0.0555179
        pink[1] = 0.99332 * pink[1] + white * 0.0750759
        pink[2] = 0.96900 * pink[2] + white * 0.1538520
        pink[3] = 0.86650 * pink[3] + white * 0.3104856
        pink[4] = 0.55000 * pink[4] + white * 0.5329522
        pink[5] = -0.7616 * pink[5] - white * 0.0168980
        val sum = pink.sum() + white * 0.5362
        pink[6] = white * 0.115926
        return (sum * PINK_GAIN).coerceIn(-1.0, 1.0)
    }

    companion object {
        const val MIN_HZ = 20.0
        const val MAX_HZ = 20000.0
        const val SWEEP_SECONDS = 20

        /** Nivel eficaz del ruido rosa: deja 12 dB de margen para sus picos. */
        const val PINK_RMS_DB = -12.0
        private const val PINK_RAW_RMS = 1.76238
        private val PINK_GAIN = 10.0.pow(PINK_RMS_DB / 20) / PINK_RAW_RMS
    }
}
