package com.khooeee.shoji.pairing

import com.khooeee.shoji.ssh.ConnectionProblem
import com.khooeee.shoji.ssh.Login
import com.khooeee.shoji.ssh.RemoteCommand
import com.khooeee.shoji.ssh.ServerIdentity
import com.khooeee.shoji.ssh.ServerKeyCheck
import java.io.IOException
import java.security.KeyPair
import net.schmizz.sshj.transport.TransportException
import net.schmizz.sshj.userauth.UserAuthException

/** Talks to a machine that may be waiting to pair, signing in with one of the pairing keys. */
class PairingRequest(private val server: TypedServer, key: KeyPair) {
    private val address = ServerIdentity.address(server.host, server.port)
    private val command = RemoteCommand(server.host, server.port, server.username, key)

    /** Connects without signing in, only to see which identity the machine shows. */
    suspend fun shownIdentity(): ServerIdentity {
        val check = ServerKeyCheck(address, saved = null)
        try {
            command.output("ready 1", check)
        } catch (e: IOException) {
            return check.refused ?: throw describe(e)
        }
        error("No identity is accepted, so this can't sign in.")
    }

    /** Passes one request on and returns the words of the reply. [rejected] says why the key may be refused. */
    suspend fun ask(request: String, identity: ServerIdentity, rejected: String): List<String> {
        val output = try {
            command.output(request, ServerKeyCheck(address, identity))
        } catch (e: IOException) {
            val isTransportError = ConnectionProblem.causes(e).drop(1).any { it is TransportException }
            throw if (e is UserAuthException && !isTransportError) PairingProblem(rejected) else describe(e)
        }
        // The user's shell may print a greeting first.
        return output.lines().lastOrNull { it.isNotBlank() }.orEmpty().trim().split(' ')
    }

    private fun describe(error: IOException): PairingProblem {
        val causes = ConnectionProblem.causes(error)
        val wasClosed = causes.any { cause -> listOf("closed", "EOF", "reset").any { it in cause.message.orEmpty() } }
        if (wasClosed) {
            return PairingProblem(
                "${server.host} closed the connection. After a few wrong tries it may turn this device away " +
                    "for a while. Wait a minute, then try again.",
            )
        }
        val message = ConnectionProblem.describe(error, server.host, server.port, Login.DeviceKey, emptyList())
        return PairingProblem(message, isUnreachable = ConnectionProblem.isUnreachable(causes))
    }
}
