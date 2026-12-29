package com.khooeee.shoji.session

import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.ssh.SshShell
import com.termux.terminal.TerminalSession
import kotlinx.coroutines.flow.MutableStateFlow

/** A terminal on a server. It stays open while other screens show. */
data class OpenSession(
    val id: String,
    /** The server as it was when the session last connected. */
    val server: HostProfile,
    val title: String,
    val shell: SshShell,
    val terminalSession: TerminalSession,
    /** What the shell calls itself, or nothing. Some programs change it many times a second. */
    val shellTitle: MutableStateFlow<String> = MutableStateFlow(""),
)
