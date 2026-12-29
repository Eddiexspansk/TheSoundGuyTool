package com.example.soundguytoolkit

import kotlin.math.log10

/** Nivel A instantáneo, pico C y nivel medio A de cada segundo. Valores sin calibrar. */
class LeqMeter(private val sampleRate: Int) {

    /** [level] y [peak] son null si no llega señal; [seconds] trae los segundos completados. */
    class Reading(val level: Double?, val peak: Double?, val seconds: List<Double>)

    private val levelMeter = LevelMeter(sampleRate, WeightingFilter.a(sampleRate))
    private val peakMeter = LevelMeter(sampleRate, WeightingFilter.c(sampleRate))
    private val filter = WeightingFilter.a(sampleRate)
    private var settling = sampleRate / 5
    private var energy = 0.0
    private var samples = 0
    private var elapsed = 0L

    fun process(buffer: ShortArray, count: Int): Reading {
        val seconds = mutableListOf<Double>()
        for (i in 0 until count) {
            val sample = filter.process(buffer[i] / 32768.0)
            if (settling > 0) {
                settling--
                continue
            }
            energy += sample * sample
            if (++samples == sampleRate) {
                val level = if (energy > 0) 10 * log10(energy / samples) + LevelMeter.FULL_SCALE_DB else -1.0
                // Con el micrófono silenciado no se está midiendo: ese segundo no cuenta
                if (level >= 0) seconds.add(level)
                energy = 0.0
                samples = 0
            }
        }
        val level = levelMeter.process(buffer, count, LevelMeter.TAU_FAST)?.level
        elapsed += count
        return Reading(
            // La primera lectura sale de muy pocas muestras y podría quedarse como máximo falso
            level.takeIf { elapsed > sampleRate },
            peakMeter.process(buffer, count, LevelMeter.TAU_FAST)?.peak,
            seconds
        )
    }
}
