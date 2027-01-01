package com.khooeee.shoji.pairing

/** The code a machine shows while it waits to pair. */
class PairingCode private constructor(val characters: String) {
    companion object {
        private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

        /** Reads a code however it was typed. Returns null until all ten characters are there. */
        fun read(typed: String): PairingCode? = typed.uppercase()
            .map { if (it == 'O') '0' else if (it == 'I' || it == 'L') '1' else it }
            .filter { it in ALPHABET }
            .takeIf { it.size == 10 }
            ?.let { PairingCode(it.joinToString("")) }

        /** Unpacks ten 5-bit code characters from 7 sound-payload bytes starting at [offset]. */
        fun fromSoundBytes(bytes: ByteArray, offset: Int): PairingCode? {
            if (offset + 7 > bytes.size) return null
            val codeText = StringBuilder(10)
            var bits = 0
            var count = 0
            for (i in offset until offset + 7) {
                bits = (bits shl 8) or (bytes[i].toInt() and 0xff)
                count += 8
                while (count >= 5 && codeText.length < 10) {
                    count -= 5
                    codeText.append(ALPHABET[(bits ushr count) and 0x1f])
                }
            }
            if ((bits and 0x3f) != 0) return null
            return PairingCode(codeText.toString())
        }
    }
}
