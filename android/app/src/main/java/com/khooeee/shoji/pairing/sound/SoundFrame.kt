package com.khooeee.shoji.pairing.sound

import kotlin.math.max

/** Framing, whitening, checksums, and Reed-Solomon verification for pairing sound packets. */
object SoundFrame {
    const val HEADER_BYTES = 6
    private const val HEADER_PARITY_BYTES = 4
    private const val MAX_PAYLOAD_BYTES = 178

    /** Deterministic per-symbol mask so repeated bytes don't repeat the same tone. */
    fun whiten(index: Int): Int = ((index * 113 + 73) xor (index * 29)) and 0xff

    /** Repairs and validates the 6-byte header, returning the payload length in 1..178 or null. */
    fun decodeHeader(raw: ByteArray): Int? {
        if (raw.size != HEADER_BYTES) return null
        val decoded = ReedSolomon.decode(raw, HEADER_PARITY_BYTES) ?: return null
        val length = decoded[0].toInt() and 0xff
        val check = decoded[1].toInt() and 0xff
        return if (length in 1..MAX_PAYLOAD_BYTES && check == crc8(length)) length else null
    }

    /** Total encoded body bytes (payload + CRC-16 + Reed-Solomon parity) for [payloadLength]. */
    fun bodyLength(payloadLength: Int): Int = payloadLength + 2 + parityLength(payloadLength)

    /** Repairs and verifies the encoded body, returning the raw payload bytes or null. */
    fun decodeBody(raw: ByteArray, payloadLength: Int): ByteArray? {
        val parityLen = parityLength(payloadLength)
        if (raw.size != payloadLength + 2 + parityLen) return null
        val decoded = ReedSolomon.decode(raw, parityLen) ?: return null
        val payload = decoded.copyOf(payloadLength)
        val expectedCrc = ((decoded[payloadLength].toInt() and 0xff) shl 8) or
            (decoded[payloadLength + 1].toInt() and 0xff)
        return if (crc16(payload) == expectedCrc) payload else null
    }

    private fun parityLength(payloadLength: Int): Int =
        max(12, (((payloadLength + 2) * 2 + 9) / 10) * 2)

    private fun crc8(length: Int): Int {
        var crc = 0x53 xor length
        repeat(8) {
            crc = if ((crc and 0x80) != 0) ((crc shl 1) xor 0x07) and 0xff else (crc shl 1) and 0xff
        }
        return crc
    }

    private fun crc16(payload: ByteArray): Int {
        var crc = 0xffff
        for (index in -1 until payload.size) {
            val byte = if (index < 0) payload.size else payload[index].toInt() and 0xff
            crc = crc xor (byte shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x1021) and 0xffff else (crc shl 1) and 0xffff
            }
        }
        return crc
    }
}
