package com.khooeee.shoji.ssh

import java.security.MessageDigest
import java.security.PublicKey
import java.util.Base64
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType

/** The public key a server at [address] proves it holds, in a form that can be saved and compared. */
data class ServerIdentity(
    val address: String,
    val algorithm: String,
    val publicKey: String,
) {
    /** Written the way `ssh-keygen -l` prints it, so the two can be compared by eye. */
    val fingerprint: String
        get() {
            val digest = MessageDigest.getInstance("SHA-256").digest(Base64.getDecoder().decode(publicKey))
            return "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(digest)
        }

    companion object {
        fun address(host: String, port: Int): String = "${host.trim().lowercase()}:$port"

        fun of(address: String, key: PublicKey): ServerIdentity = ServerIdentity(
            address = address,
            algorithm = KeyType.fromKey(key).toString(),
            publicKey = Base64.getEncoder()
                .encodeToString(Buffer.PlainBuffer().putPublicKey(key).compactData),
        )
    }
}
