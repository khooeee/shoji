package com.khooeee.shoji.pairing

import com.khooeee.shoji.ssh.ServerIdentity
import com.khooeee.shoji.ssh.openSshPublicKey
import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.PublicKey
import java.security.Signature
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lets this device sign in to a machine that waits to pair. `pair/PROTOCOL.md` describes the steps.
 *
 * Only trust [identity], which is what the machine showed, once [finish] has returned.
 */
class Pairing private constructor(val server: TypedServer, val identity: ServerIdentity) {

    /** Adds [deviceKey] to the machine, and checks that the machine knows the [code]. */
    suspend fun finish(code: PairingCode, deviceKey: PublicKey, device: String) {
        val key = withContext(Dispatchers.Default) { PairingKey.from(code, server.username) }
        val keys = "${identity.algorithm} ${identity.publicKey} ${openSshPublicKey(deviceKey)}"
        val reply = PairingRequest(server, key).ask(
            "pair 1 $keys $device",
            identity,
            rejected = "That code didn't work. Check it, or run npm start again for a new one.",
        )
        if (reply.size == 2 && reply[0] == "refused") throw PairingProblem(describeRefusal(reply[1]))
        if (reply.size != 3 || reply[0] != "paired" || reply[1] != "1") throw PairingProblem(differentVersions(server))
        if (!isSigned(reply[2], "shoji-pair 1 $keys", key)) {
            throw PairingProblem("${server.host} couldn't prove that it knows the code, so Shoji didn't save it.")
        }
    }

    private fun isSigned(signature: String, text: String, key: KeyPair): Boolean = try {
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key.public)
            update(text.toByteArray())
            verify(Base64.getDecoder().decode(signature))
        }
    } catch (_: GeneralSecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun describeRefusal(reason: String): String = when (reason) {
        "used" -> "Another device just used that code. Run npm start again for a new one."
        "wrong-server" ->
            "${server.host} isn't the machine that shows the code. Someone may be in between, so Shoji didn't save it."
        "failed" ->
            "${server.host} couldn't add this device. Check that ${server.username} can change " +
                "~/.ssh/authorized_keys there."
        else -> differentVersions(server)
    }

    companion object {
        /** Asks a machine whether it is ready to pair. Throws a [PairingProblem] if it isn't. */
        suspend fun begin(server: TypedServer): Pairing {
            val request = PairingRequest(server, PairingKey.ready())
            val identity = request.shownIdentity()
            val reply = request.ask(
                "ready 1",
                identity,
                rejected = "SSH works on ${server.host}, but nothing there is waiting to pair with " +
                    "${server.username}. Run npm start in shoji/pair, and check the username.",
            )
            if (reply != listOf("ready", "1")) throw PairingProblem(differentVersions(server))
            return Pairing(server, identity)
        }

        private fun differentVersions(server: TypedServer) =
            "Shoji and ${server.host} don't pair in the same way. Update Shoji, and the shoji folder on ${server.host}."
    }
}
