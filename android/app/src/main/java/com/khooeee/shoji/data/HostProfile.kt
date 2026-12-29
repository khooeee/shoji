package com.khooeee.shoji.data

import com.khooeee.shoji.ssh.serverLogin

data class HostProfile(
    val id: String,
    /** May be empty. Show the [title] instead. */
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val signIn: SignIn = SignIn.Password,
    /** Shell command typed after connect (e.g. `cd ~/code && tmux a`). Blank/null = none. */
    val startupCommand: String? = null,
) {
    val title: String get() = name.ifEmpty { host }

    val login: String get() = serverLogin(username, host, port)
}
