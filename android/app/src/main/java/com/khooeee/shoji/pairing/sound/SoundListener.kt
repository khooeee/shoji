package com.khooeee.shoji.pairing.sound

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.khooeee.shoji.pairing.PairingInvitation
import com.khooeee.shoji.pairing.PairingProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val MIC_ERROR = "Couldn't use the microphone."

/**
 * Listens through the microphone until it hears a valid Shoji pairing invitation, reporting the
 * current input level along the way. Stops and releases the microphone when cancelled or done.
 */
@SuppressLint("MissingPermission")
suspend fun listenForInvitation(onLevel: (Float) -> Unit): PairingInvitation = withContext(Dispatchers.Default) {
    val (recorder, sampleRate) = openRecorder() ?: throw PairingProblem(MIC_ERROR)
    val decoder = SoundDecoder(sampleRate)
    val pcm = ShortArray(1024)
    val floats = FloatArray(pcm.size)
    var lastLevelAt = 0L

    try {
        try {
            recorder.startRecording()
        } catch (_: IllegalStateException) {
            throw PairingProblem(MIC_ERROR)
        }
        if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            throw PairingProblem(MIC_ERROR)
        }

        var invitation: PairingInvitation? = null
        while (invitation == null) {
            ensureActive()
            val read = recorder.read(pcm, 0, pcm.size)
            if (read < 0) throw PairingProblem("Couldn't read from the microphone.")
            if (read == 0) continue

            for (i in 0 until read) floats[i] = pcm[i] / 32768f
            invitation = decoder.feed(floats, read)

            val now = System.nanoTime()
            if (now - lastLevelAt >= 60_000_000L) {
                lastLevelAt = now
                val level = decoder.level
                withContext(Dispatchers.Main) { onLevel(level) }
            }
        }
        invitation
    } finally {
        runCatching { recorder.stop() }
        recorder.release()
    }
}

@SuppressLint("MissingPermission")
private fun openRecorder(): Pair<AudioRecord, Int>? {
    val rates = intArrayOf(48_000, 44_100, 16_000)
    // Prefer unprocessed audio so automatic gain or voice filters don't distort pairing tones.
    val sources = intArrayOf(
        MediaRecorder.AudioSource.UNPROCESSED,
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
        MediaRecorder.AudioSource.MIC,
    )
    for (rate in rates) {
        val minBuffer = AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) continue
        val bufferBytes = maxOf(minBuffer * 2, 4096)
        for (source in sources) {
            val recorder = try {
                AudioRecord(
                    source,
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes,
                )
            } catch (_: SecurityException) {
                throw PairingProblem(PairingProblem.MIC_DENIED)
            } catch (_: IllegalArgumentException) {
                continue
            }
            if (recorder.state == AudioRecord.STATE_INITIALIZED) return recorder to rate
            recorder.release()
        }
    }
    return null
}
