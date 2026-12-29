package com.khooeee.shoji.ssh

import java.security.PublicKey
import java.util.Base64
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType

/** The kind of key, then the key in base64, as in `~/.ssh/authorized_keys`. */
fun openSshPublicKey(key: PublicKey): String {
    val encoded = Base64.getEncoder().encodeToString(Buffer.PlainBuffer().putPublicKey(key).compactData)
    return "${KeyType.fromKey(key)} $encoded"
}
