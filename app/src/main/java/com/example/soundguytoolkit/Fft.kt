package com.example.soundguytoolkit

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Transformada rápida de Fourier compleja (radix 2) para un tamaño fijo. */
class Fft(private val size: Int) {

    private val cosTable = DoubleArray(size / 2) { cos(2 * PI * it / size) }
    private val sinTable = DoubleArray(size / 2) { sin(2 * PI * it / size) }

    init {
        require(size > 1 && size and (size - 1) == 0) { "El tamaño debe ser potencia de 2" }
    }

    /** Sustituye [re] e [im] por su transformada. */
    fun transform(re: DoubleArray, im: DoubleArray) {
        reorder(re, im)
        var half = 1
        while (half < size) {
            val stride = size / (2 * half)
            for (start in 0 until size step 2 * half) {
                for (k in 0 until half) {
                    val c = cosTable[k * stride]
                    val s = sinTable[k * stride]
                    val a = start + k
                    val b = a + half
                    val tr = re[b] * c + im[b] * s
                    val ti = im[b] * c - re[b] * s
                    re[b] = re[a] - tr
                    im[b] = im[a] - ti
                    re[a] += tr
                    im[a] += ti
                }
            }
            half *= 2
        }
    }

    private fun reorder(re: DoubleArray, im: DoubleArray) {
        var j = 0
        for (i in 1 until size) {
            var bit = size shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                re[i] = re[j].also { re[j] = re[i] }
                im[i] = im[j].also { im[j] = im[i] }
            }
        }
    }
}
