package com.khooeee.shoji.ssh

import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.Signature
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.SSHPacket
import net.schmizz.sshj.signature.SignatureECDSA
import net.schmizz.sshj.userauth.UserAuthException
import net.schmizz.sshj.userauth.keyprovider.KeyPairWrapper
import net.schmizz.sshj.userauth.method.AuthPublickey

/**
 * Signs in with a P-256 [key] whose private half can be used but not read.
 *
 * sshj always signs with Bouncy Castle, which has to read the private key. Leaving the choice open
 * lets Android pick the Keystore, where the key is.
 */
class StoredKeyLogin(private val key: KeyPair) : AuthPublickey(KeyPairWrapper(key)) {
    override fun putSig(reqBuf: SSHPacket): SSHPacket {
        val toSign = Buffer.PlainBuffer().putString(params.transport.sessionID).putBuffer(reqBuf).compactData
        val signature = try {
            Signature.getInstance("SHA256withECDSA").run {
                initSign(key.private)
                update(toSign)
                sign()
            }
        } catch (e: GeneralSecurityException) {
            throw UserAuthException("This device's key couldn't be used", e)
        }
        val format = SignatureECDSA.Factory256().create()
        reqBuf.putSignature(format.signatureName, format.encode(signature))
        return reqBuf
    }
}
