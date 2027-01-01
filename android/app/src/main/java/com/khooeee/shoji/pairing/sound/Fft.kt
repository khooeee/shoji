package com.khooeee.shoji.pairing.sound

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Reusable radix-2 FFT with a Hann window for tone detection. */
class Fft(private val size: Int) {
    init {
        require(size > 0 && (size and (size - 1)) == 0) { "FFT size must be a power of two." }
    }

    private val hann = DoubleArray(size) { 0.5 * (1.0 - cos(2.0 * PI * it / size)) }
    private val re = DoubleArray(size)
    private val im = DoubleArray(size)

    /** Writes squared magnitudes for bins 0..size/2-1 into [out]. */
    fun powerSpectrum(samples: FloatArray, start: Int, out: DoubleArray) {
        for (i in 0 until size) {
            re[i] = samples[start + i].toDouble() * hann[i]
            im[i] = 0.0
        }

        var j = 0
        for (i in 1 until size) {
            var bit = size shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tmp = re[i]
                re[i] = re[j]
                re[j] = tmp
            }
        }

        var len = 2
        while (len <= size) {
            val angle = -2.0 * PI / len
            val wRe = cos(angle)
            val wIm = sin(angle)
            val half = len shr 1
            var i = 0
            while (i < size) {
                var curRe = 1.0
                var curIm = 0.0
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * curRe - im[i + k + half] * curIm
                    val vIm = re[i + k + half] * curIm + im[i + k + half] * curRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextRe = curRe * wRe - curIm * wIm
                    curIm = curRe * wIm + curIm * wRe
                    curRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }

        val halfSize = size shr 1
        for (i in 0 until halfSize) {
            out[i] = re[i] * re[i] + im[i] * im[i]
        }
    }
}
