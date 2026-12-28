package com.khooeee.shoji.ssh

import java.security.PublicKey
import java.util.Base64
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType

/** The line that lets [key] sign in, once it is in `~/.ssh/authorized_keys` on a server. */
fun authorizedKeysLine(key: PublicKey): String {
    val encoded = Base64.getEncoder().encodeToString(Buffer.PlainBuffer().putPublicKey(key).compactData)
    return "${KeyType.fromKey(key)} $encoded shoji"
}
