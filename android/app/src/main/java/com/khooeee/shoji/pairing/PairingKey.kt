package com.khooeee.shoji.pairing

import java.math.BigInteger
import java.security.KeyPair
import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import net.schmizz.sshj.common.SecurityUtils
import org.bouncycastle.jce.ECNamedCurveTable
import org.bouncycastle.jce.spec.ECPrivateKeySpec
import org.bouncycastle.jce.spec.ECPublicKeySpec

/** The keys a device and a machine share while they pair. `pair/PROTOCOL.md` describes them. */
object PairingKey {
    /** The key every copy of Shoji knows. It is only good for asking whether a machine is ready. */
    fun ready(): KeyPair = keyPair(sha256("shoji-pair 1 ready"))

    /**
     * The key made from the [code]. The machine makes the same one, so the code itself is never sent.
     * This is slow on purpose, so that nobody can try all codes.
     */
    fun from(code: PairingCode, username: String): KeyPair {
        val salt = sha256("shoji-pair 1 $username").copyOf(8)
        val spec = PBEKeySpec(code.characters.toCharArray(), salt, 600_000, 256)
        return keyPair(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
    }

    private fun sha256(text: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())

    /** Makes a P-256 key from 32 bytes. */
    private fun keyPair(secret: ByteArray): KeyPair {
        val curve = ECNamedCurveTable.getParameterSpec("secp256r1")
        val number = BigInteger(1, secret)
        val keys = SecurityUtils.getKeyFactory("ECDSA")
        return KeyPair(
            keys.generatePublic(ECPublicKeySpec(curve.g.multiply(number), curve)),
            keys.generatePrivate(ECPrivateKeySpec(number, curve)),
        )
    }
}
