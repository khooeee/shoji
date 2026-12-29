package com.khooeee.shoji.ssh

import java.io.IOException
import java.security.KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import net.schmizz.sshj.SSHClient

/** Signs in to a server with a key, runs one command without a terminal, and gives what it prints. */
class RemoteCommand(
    private val host: String,
    private val port: Int,
    private val username: String,
    private val key: KeyPair,
) {
    /** Accepts only the server [check] lets through. Throws whatever sshj does. */
    suspend fun output(command: String, check: ServerKeyCheck): String = runInterruptible(Dispatchers.IO) {
        val ssh = SSHClient().apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            timeout = SILENCE_TIMEOUT_MS
            addHostKeyVerifier(check)
        }
        try {
            ssh.connect(host, port)
            ssh.auth(username, StoredKeyLogin(key))
            ssh.startSession().exec(command).inputStream.use { stream ->
                val output = stream.readUpTo(MAX_OUTPUT_BYTES + 1)
                // Shoji may not trust this server yet, so it doesn't get to fill the memory.
                if (output.size > MAX_OUTPUT_BYTES) throw IOException("The server sent too much.")
                output.decodeToString()
            }
        } finally {
            runCatching { ssh.disconnect() }
        }
    }

    private fun java.io.InputStream.readUpTo(limit: Int): ByteArray {
        val buffer = ByteArray(limit)
        var length = 0
        while (length < limit) {
            val read = read(buffer, length, limit - length)
            if (read < 0) break
            length += read
        }
        return buffer.copyOf(length)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val SILENCE_TIMEOUT_MS = 30_000
        const val MAX_OUTPUT_BYTES = 65_536
    }
}
