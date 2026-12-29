package com.khooeee.shoji.ssh

import java.security.PublicKey

/** The line that lets [key] sign in, once it is in `~/.ssh/authorized_keys` on a server. */
fun authorizedKeysLine(key: PublicKey): String = "${openSshPublicKey(key)} shoji"
