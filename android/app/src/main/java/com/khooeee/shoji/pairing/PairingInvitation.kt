package com.khooeee.shoji.pairing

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
        get() = servers.firstOrNull()?.let { server ->
            val host = if (':' in server.host && port != 22) "[${server.host}]" else server.host
            if (port == 22) "$username@$host" else "$username@$host:$port"
        }

    companion object {
        private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

        /** Decodes a compact binary payload from a pairing sound, or null if malformed. */
        fun fromSoundBytes(bytes: ByteArray): PairingInvitation? {
            if (bytes.size < 9) return null
            val flags = bytes[0].toInt() and 0xff
            if ((flags ushr 4) != 1 || (flags and 0x0e) != 0) return null
            val hasCustomPort = (flags and 0x01) != 0

            val codeText = StringBuilder(10)
            var bits = 0
            var count = 0
            for (i in 1..7) {
                bits = (bits shl 8) or (bytes[i].toInt() and 0xff)
                count += 8
                while (count >= 5 && codeText.length < 10) {
                    count -= 5
                    codeText.append(ALPHABET[(bits ushr count) and 0x1f])
                }
            }
            if ((bits and 0x3f) != 0) return null
            val code = PairingCode.read(codeText.toString()) ?: return null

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
            if (userLen == 0 || offset + userLen > bytes.size) return null
            val username = decodeUtf8(bytes, offset, userLen) ?: return null
            offset += userLen
            if (username.isEmpty() || username.any(Char::isWhitespace)) return null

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
                    if (offset + tag > bytes.size) return null
                    val text = decodeUtf8(bytes, offset, tag) ?: return null
                    offset += tag
                    if (text.isEmpty() || text.any(Char::isWhitespace)) return null
                    text
                }
                servers += TypedServer(username, host, port)
            }

            return PairingInvitation(code, username, port, servers)
        }

        private fun decodeUtf8(bytes: ByteArray, offset: Int, length: Int): String? = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes, offset, length))
                .toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }
}
