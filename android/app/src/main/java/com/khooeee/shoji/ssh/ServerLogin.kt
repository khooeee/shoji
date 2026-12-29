package com.khooeee.shoji.ssh

/** Who signs in where, such as `pat@laptop.local`. The port only shows when it isn't the usual one. */
fun serverLogin(username: String, host: String, port: Int): String =
    if (port == 22) "$username@$host" else "$username@$host:$port"
