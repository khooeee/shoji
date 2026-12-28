package com.khooeee.shoji.ssh

import java.security.PublicKey
import net.schmizz.sshj.transport.verification.HostKeyVerifier

/**
 * Lets a connection continue only if the server shows the [saved] identity.
 *
 * Anything else is turned down and kept in [refused]. The user is asked about it once the
 * connection is closed, because the server and sshj would both time out waiting for an answer.
 */
class ServerKeyCheck(
    private val address: String,
    private val saved: ServerIdentity?,
) : HostKeyVerifier {
    @Volatile
    var refused: ServerIdentity? = null
        private set

    override fun verify(hostname: String?, port: Int, key: PublicKey): Boolean {
        val shown = ServerIdentity.of(address, key)
        if (shown == saved) return true
        refused = shown
        return false
    }

    /** Asks for the kind of key already saved, so a server with several doesn't look like it changed. */
    override fun findExistingAlgorithms(hostname: String?, port: Int): List<String> = when (saved?.algorithm) {
        null -> emptyList()
        "ssh-rsa" -> listOf("rsa-sha2-512", "rsa-sha2-256", "ssh-rsa")
        else -> listOf(saved.algorithm)
    }
}
