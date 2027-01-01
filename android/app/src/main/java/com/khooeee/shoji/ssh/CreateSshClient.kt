package com.khooeee.shoji.ssh

import net.schmizz.sshj.SSHClient

private const val CONNECT_TIMEOUT_MS = 15_000

/** Creates an [SSHClient] configured with the shared connect timeout and host key verifier. */
fun createSshClient(check: ServerKeyCheck, socketTimeoutMs: Int? = null): SSHClient = SSHClient().apply {
    connectTimeout = CONNECT_TIMEOUT_MS
    if (socketTimeoutMs != null) timeout = socketTimeoutMs
    addHostKeyVerifier(check)
}
