package com.khooeee.shoji.ssh

/** Where to open a shell, how to sign in, and what to type first. */
class ShellTarget(
    val host: String,
    val port: Int,
    val username: String,
    val login: Login,
    val openingInput: String,
)
