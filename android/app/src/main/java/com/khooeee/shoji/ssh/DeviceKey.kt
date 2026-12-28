package com.khooeee.shoji.ssh

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import net.schmizz.sshj.common.SecurityUtils

/** The key this device signs in with. It is made inside the Android Keystore and can't leave it. */
object DeviceKey {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "shoji_device_key"

    /** Returns the key, making it the first time. This is too slow for the main thread. */
    @Synchronized
    fun loadOrCreate(): KeyPair {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val saved = keyStore.getKey(ALIAS, null) as? PrivateKey
        if (saved != null) return KeyPair(readable(keyStore.getCertificate(ALIAS).publicKey), saved)

        val created = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE).run {
            initialize(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build(),
            )
            generateKeyPair()
        }
        return KeyPair(readable(created.public), created.private)
    }

    /** The Keystore has its own kind of public key. sshj needs the kind it makes itself. */
    private fun readable(key: PublicKey): PublicKey =
        SecurityUtils.getKeyFactory("ECDSA").generatePublic(X509EncodedKeySpec(key.encoded))
}
