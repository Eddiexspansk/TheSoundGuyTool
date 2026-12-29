package com.example.soundguytoolkit

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/** Registro de niveles segundo a segundo. Los valores están sin calibrar. */
class LeqLog {

    private val levels = ArrayList<Float>()
    private var energy = 0.0

    /** Momento en que empezó el registro, en ms desde 1970; 0 si aún no ha empezado. */
    var startedAt = 0L

    var maxLevel: Double? = null
        private set
    var peak: Double? = null
        private set

    val seconds get() = levels.size

    fun add(reading: LeqMeter.Reading) {
        reading.level?.let { maxLevel = max(it, maxLevel ?: it) }
        reading.peak?.let { peak = max(it, peak ?: it) }
        reading.seconds.forEach(::addSecond)
    }

    fun addSecond(level: Double) {
        levels.add(level.toFloat())
        energy += power(level)
    }

    /** Nivel medio de todo el registro, o null si está vacío. */
    fun total(): Double? = if (levels.isEmpty()) null else 10 * log10(energy / levels.size)

    /** Nivel medio de los últimos [count] segundos medidos. */
    fun last(count: Int): Double? = average((levels.size - count).coerceAtLeast(0), levels.size)

    /** Nivel medio de cada minuto; el último puede estar incompleto. */
    fun minutes(): List<Double> =
        (0 until levels.size step 60).mapNotNull { average(it, minOf(it + 60, levels.size)) }

    private fun average(from: Int, to: Int): Double? {
        if (from >= to) return null
        var sum = 0.0
        for (i in from until to) sum += power(levels[i].toDouble())
        return 10 * log10(sum / (to - from))
    }

    /** Escribe el registro sin cerrar [output]. */
    fun write(output: OutputStream) {
        val data = DataOutputStream(output.buffered())
        data.writeInt(FORMAT)
        data.writeLong(startedAt)
        data.writeDouble(maxLevel ?: Double.NaN)
        data.writeDouble(peak ?: Double.NaN)
        data.writeInt(levels.size)
        levels.forEach(data::writeFloat)
        data.flush()
    }

    companion object {
        private const val FORMAT = 1

        fun read(input: InputStream): LeqLog = DataInputStream(input.buffered()).use { data ->
            require(data.readInt() == FORMAT) { "Formato desconocido" }
            LeqLog().apply {
                startedAt = data.readLong()
                maxLevel = data.readDouble().takeUnless { it.isNaN() }
                peak = data.readDouble().takeUnless { it.isNaN() }
                repeat(data.readInt()) { addSecond(data.readFloat().toDouble()) }
            }
        }

        private fun power(level: Double) = 10.0.pow(level / 10)
    }
}
