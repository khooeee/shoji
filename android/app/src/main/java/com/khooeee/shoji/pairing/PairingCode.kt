package com.khooeee.shoji.pairing

/** The code a machine shows while it waits to pair. */
class PairingCode private constructor(val characters: String) {
    companion object {
        /** Reads a code however it was typed. Returns null until all ten characters are there. */
        fun read(typed: String): PairingCode? = typed.uppercase()
            .map { if (it == 'O') '0' else if (it == 'I' || it == 'L') '1' else it }
            .filter { it in "0123456789ABCDEFGHJKMNPQRSTVWXYZ" }
            .takeIf { it.size == 10 }
            ?.let { PairingCode(it.joinToString("")) }
    }
}
