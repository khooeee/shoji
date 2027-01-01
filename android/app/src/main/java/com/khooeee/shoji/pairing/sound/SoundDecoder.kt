package com.khooeee.shoji.pairing.sound

import com.khooeee.shoji.pairing.PairingInvitation
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Decodes Shoji pairing invitations from a continuous stream of microphone audio.
 * `pair/PROTOCOL.md` describes the sound format.
 */
class SoundDecoder(private val inputSampleRate: Int = TARGET_SAMPLE_RATE) {
    /** Smoothed microphone loudness in 0..1 for the listening indicator. */
    var level: Float = 0f
        private set

    private val fft = Fft(FFT_SIZE)
    private val power = DoubleArray(FFT_SIZE / 2)

    private var resamplePos = 0.0
    private var prevSample = 0f
    private var hasPrev = false

    private var samples = FloatArray(32_768)
    private var sampleCount = 0
    private var sampleBase = 0
    private var nextHopSample = 0

    private val syncA = ArrayList<Double>(SYNC_HISTORY + 16)
    private val syncB = ArrayList<Double>(SYNC_HISTORY + 16)

    private val peakStarts = ArrayList<Int>(32)
    private val peakScores = ArrayList<Double>(32)
    private var bestScore = 0.0
    private var peakHopsRemaining = 0
    private var ignorePeaksUntil = -1

    private var activePreambleEndStart = -1
    private var expectedPayloadLength = -1

    /** Feeds mono PCM samples in -1..1 and returns a decoded invitation as soon as one arrives. */
    fun feed(chunk: FloatArray, count: Int = chunk.size): PairingInvitation? {
        if (count <= 0) return null
        updateLevel(chunk, count)
        appendResampled(chunk, count)

        while (nextHopSample + FFT_SIZE <= sampleBase + sampleCount) {
            val localStart = nextHopSample - sampleBase
            if (activePreambleEndStart < 0) processSyncHop(localStart, nextHopSample)
            nextHopSample += HOP_SIZE

            if (activePreambleEndStart >= 0) {
                when (val outcome = tryDecodeActive()) {
                    is DecodeOutcome.Decoded -> return outcome.invitation
                    DecodeOutcome.Waiting -> Unit
                    DecodeOutcome.Failed -> resetAfterFailedPeak()
                }
            }
        }

        compact()
        return null
    }

    private fun resetAfterFailedPeak() {
        val failedAt = activePreambleEndStart
        ignorePeaksUntil = failedAt + SYMBOL_SAMPLES / 2
        activePreambleEndStart = -1
        expectedPayloadLength = -1
        syncA.clear()
        syncB.clear()
        peakStarts.clear()
        peakScores.clear()
        bestScore = 0.0
        peakHopsRemaining = 0
        nextHopSample = max(sampleBase, failedAt - 5 * SYMBOL_SAMPLES)
    }

    private fun updateLevel(chunk: FloatArray, count: Int) {
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = chunk[i].toDouble()
            sumSq += s * s
        }
        val normalized = (sqrt(sumSq / count).toFloat() * 6f).coerceIn(0f, 1f)
        level = level * 0.6f + normalized * 0.4f
    }

    private fun appendResampled(chunk: FloatArray, count: Int) {
        if (inputSampleRate == TARGET_SAMPLE_RATE) {
            ensureCapacity(sampleCount + count)
            System.arraycopy(chunk, 0, samples, sampleCount, count)
            sampleCount += count
            return
        }

        val step = inputSampleRate.toDouble() / TARGET_SAMPLE_RATE
        if (!hasPrev) {
            prevSample = chunk[0]
            hasPrev = true
        }
        while (resamplePos < count) {
            val idx = resamplePos.toInt()
            val frac = (resamplePos - idx).toFloat()
            val s0 = if (idx == 0) prevSample else chunk[idx - 1]
            val s1 = chunk[idx]
            ensureCapacity(sampleCount + 1)
            samples[sampleCount++] = s0 + (s1 - s0) * frac
            resamplePos += step
        }
        resamplePos -= count
        prevSample = chunk[count - 1]
    }

    private fun ensureCapacity(needed: Int) {
        if (needed <= samples.size) return
        var newSize = samples.size
        while (newSize < needed) newSize *= 2
        samples = samples.copyOf(newSize)
    }

    private fun processSyncHop(localStart: Int, globalStart: Int) {
        fft.powerSpectrum(samples, localStart, power)
        var band = 1e-12
        for (bin in BAND_START..BAND_END) band += power[bin]

        syncA.add(2.0 * sqrt(power[30] * power[102]) / band)
        syncB.add(2.0 * sqrt(power[32] * power[104]) / band)

        if (syncA.size > SYNC_HISTORY) {
            val drop = syncA.size - SYNC_HISTORY
            syncA.subList(0, drop).clear()
            syncB.subList(0, drop).clear()
        }

        val last = syncA.size - 1
        if (last >= 5 * HOPS_PER_SYMBOL) {
            var score = 0.0
            var strong = 0
            for (k in 0 until 6) {
                val idx = last - (5 - k) * HOPS_PER_SYMBOL
                val expected = if (PREAMBLE_IS_B[k]) syncB[idx] else syncA[idx]
                val other = if (PREAMBLE_IS_B[k]) syncA[idx] else syncB[idx]
                score += expected - other
                if (expected > 0.08 && expected > 2.0 * other) strong++
            }

            if (strong >= 5 && score > 0.9 && globalStart > ignorePeaksUntil) {
                if (peakHopsRemaining == 0) {
                    peakStarts.clear()
                    peakScores.clear()
                    bestScore = score
                    peakHopsRemaining = HOPS_PER_SYMBOL
                } else if (score > bestScore) {
                    bestScore = score
                    peakHopsRemaining = HOPS_PER_SYMBOL
                }
                peakStarts.add(globalStart)
                peakScores.add(score)
            }
        }

        if (peakHopsRemaining > 0) {
            peakHopsRemaining--
            if (peakHopsRemaining == 0 && peakStarts.isNotEmpty()) {
                val cutoff = bestScore * 0.92
                var firstStart = -1
                var lastStart = -1
                for (i in peakStarts.indices) {
                    if (peakScores[i] >= cutoff) {
                        if (firstStart < 0) firstStart = peakStarts[i]
                        lastStart = peakStarts[i]
                    }
                }
                activePreambleEndStart = ((firstStart + lastStart) / 2.0).roundToInt()
                expectedPayloadLength = -1
                peakStarts.clear()
                peakScores.clear()
                bestScore = 0.0
            }
        }
    }

    private sealed interface DecodeOutcome {
        data class Decoded(val invitation: PairingInvitation) : DecodeOutcome
        data object Waiting : DecodeOutcome
        data object Failed : DecodeOutcome
    }

    private fun tryDecodeActive(): DecodeOutcome {
        val haveUntil = sampleBase + sampleCount

        if (expectedPayloadLength < 0) {
            if (haveUntil < activePreambleEndStart + SoundFrame.HEADER_BYTES * SYMBOL_SAMPLES + FFT_SIZE) {
                return DecodeOutcome.Waiting
            }
            val headerRaw = ByteArray(SoundFrame.HEADER_BYTES) { i ->
                decodeSymbolAt(activePreambleEndStart + (i + 1) * SYMBOL_SAMPLES, i)
            }
            expectedPayloadLength = SoundFrame.decodeHeader(headerRaw) ?: return DecodeOutcome.Failed
        }

        val payloadLength = expectedPayloadLength
        val bodyLen = SoundFrame.bodyLength(payloadLength)
        if (haveUntil < activePreambleEndStart + (SoundFrame.HEADER_BYTES + bodyLen) * SYMBOL_SAMPLES + FFT_SIZE) {
            return DecodeOutcome.Waiting
        }

        val bodyRaw = ByteArray(bodyLen) { i ->
            decodeSymbolAt(
                activePreambleEndStart + (SoundFrame.HEADER_BYTES + 1 + i) * SYMBOL_SAMPLES,
                SoundFrame.HEADER_BYTES + i,
            )
        }
        val payload = SoundFrame.decodeBody(bodyRaw, payloadLength) ?: return DecodeOutcome.Failed
        val invitation = PairingInvitation.fromSoundBytes(payload) ?: return DecodeOutcome.Failed
        return DecodeOutcome.Decoded(invitation)
    }

    private fun decodeSymbolAt(globalWindowStart: Int, byteIndex: Int): Byte {
        fft.powerSpectrum(samples, globalWindowStart - sampleBase, power)
        val high = strongestNibble(34)
        val low = strongestNibble(68)
        return (((high shl 4) or low) xor SoundFrame.whiten(byteIndex)).toByte()
    }

    private fun strongestNibble(startBin: Int): Int {
        var best = 0
        var bestPower = -1.0
        for (n in 0 until 16) {
            val p = power[startBin + 2 * n]
            if (p > bestPower) {
                bestPower = p
                best = n
            }
        }
        return best
    }

    private fun compact() {
        val keepFrom = if (activePreambleEndStart >= 0) {
            max(0, activePreambleEndStart - 6 * SYMBOL_SAMPLES)
        } else {
            max(0, nextHopSample - 8 * SYMBOL_SAMPLES)
        }
        val drop = keepFrom - sampleBase
        if (drop > 8192) {
            val remaining = sampleCount - drop
            if (remaining > 0) System.arraycopy(samples, drop, samples, 0, remaining)
            sampleCount = max(0, remaining)
            sampleBase += drop
        }
    }

    companion object {
        private const val TARGET_SAMPLE_RATE = 48_000
        private const val FFT_SIZE = 1024
        private const val HOP_SIZE = 128
        private const val SYMBOL_SAMPLES = 2048
        private const val HOPS_PER_SYMBOL = SYMBOL_SAMPLES / HOP_SIZE
        private const val SYNC_HISTORY = 6 * HOPS_PER_SYMBOL + 8
        private const val BAND_START = 26
        private const val BAND_END = 110

        // Preamble pattern: [A, B, A, B, A, A]
        private val PREAMBLE_IS_B = booleanArrayOf(false, true, false, true, false, false)
    }
}
