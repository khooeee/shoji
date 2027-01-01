package com.khooeee.shoji.pairing

import com.khooeee.shoji.ssh.serverLogin
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** What a machine's pairing sound carries. `pair/PROTOCOL.md` describes the layout. */
data class PairingInvitation(
    val code: PairingCode,
    val username: String,
    val port: Int,
    /** Where the machine may be reached, best first. Empty if it doesn't know. */
    val servers: List<TypedServer>,
) {
    /** The first server, written the way the machine shows it. */
    val bestServer: String?
        get() = servers.firstOrNull()?.let { serverLogin(username, it.host, port) }

    companion object {
        /** Decodes a compact binary payload from a pairing sound, or null if malformed. */
        fun fromSoundBytes(bytes: ByteArray): PairingInvitation? {
            if (bytes.size < 9) return null
            val flags = bytes[0].toInt() and 0xff
            if ((flags ushr 4) != 1 || (flags and 0x0e) != 0) return null
            val hasCustomPort = (flags and 0x01) != 0

            val code = PairingCode.fromSoundBytes(bytes, offset = 1) ?: return null

            var offset = 8
            val port = if (hasCustomPort) {
                if (offset + 2 > bytes.size) return null
                val custom = ((bytes[offset].toInt() and 0xff) shl 8) or (bytes[offset + 1].toInt() and 0xff)
                offset += 2
                if (custom !in 1..65535) return null
                custom
            } else {
                22
            }

            if (offset >= bytes.size) return null
            val userLen = bytes[offset++].toInt() and 0xff
            val username = readToken(bytes, offset, userLen) ?: return null
            offset += userLen

            val servers = mutableListOf<TypedServer>()
            while (offset < bytes.size) {
                val tag = bytes[offset++].toInt() and 0xff
                val host = if (tag == 0) {
                    if (offset + 4 > bytes.size) return null
                    val b0 = bytes[offset].toInt() and 0xff
                    val b1 = bytes[offset + 1].toInt() and 0xff
                    val b2 = bytes[offset + 2].toInt() and 0xff
                    val b3 = bytes[offset + 3].toInt() and 0xff
                    offset += 4
                    "$b0.$b1.$b2.$b3"
                } else {
                    val text = readToken(bytes, offset, tag) ?: return null
                    offset += tag
                    text
                }
                servers += TypedServer(username, host, port)
            }

            return PairingInvitation(code, username, port, servers)
        }

        private fun readToken(bytes: ByteArray, offset: Int, length: Int): String? {
            if (length <= 0 || offset + length > bytes.size) return null
            val text = try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, offset, length))
                    .toString()
            } catch (_: CharacterCodingException) {
                return null
            }
            return text.takeUnless { it.any(Char::isWhitespace) }
        }
    }
}
