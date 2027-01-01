package com.khooeee.shoji.ssh

/** Who signs in where, such as `pat@laptop.local`. The port only shows when it isn't the usual one. */
fun serverLogin(username: String, host: String, port: Int): String {
    val formattedHost = if (':' in host && port != 22) "[$host]" else host
    return if (port == 22) "$username@$formattedHost" else "$username@$formattedHost:$port"
}
