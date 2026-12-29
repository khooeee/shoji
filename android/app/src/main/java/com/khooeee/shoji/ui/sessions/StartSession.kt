package com.khooeee.shoji.ui.sessions

import com.khooeee.shoji.session.PendingOpen
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ssh.Login
import com.khooeee.shoji.ssh.ServerTrust
import com.khooeee.shoji.ssh.SshShell
import com.khooeee.shoji.ssh.openingInput
import com.khooeee.shoji.terminal.NoOpTerminalSessionClient
import com.khooeee.shoji.ui.theme.TerminalTheme
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient

/** Opens a shell on the server in [pending]. It connects once its terminal is on screen. */
fun startSession(
    sessionManager: SessionManager,
    serverTrust: ServerTrust,
    pending: PendingOpen,
    login: Login,
    terminalTheme: TerminalTheme,
) {
    val shell = SshShell(
        host = pending.host,
        port = pending.port,
        username = pending.username,
        login = login,
        openingInput = openingInput(pending.startupCommand, terminalTheme),
        trust = serverTrust,
    )
    val terminal = TerminalSession(
        shell,
        /* transcriptRows */ 2000,
        object : TerminalSessionClient by NoOpTerminalSessionClient {
            override fun onTextChanged(changedSession: TerminalSession) {
                sessionManager.onTerminalActivity(changedSession)
            }

            override fun onTitleChanged(changedSession: TerminalSession) {
                sessionManager.onTitleChanged(changedSession)
            }

            override fun onSessionFinished(finishedSession: TerminalSession) {
                sessionManager.onTerminalFinished(finishedSession)
            }
        },
    )
    sessionManager.register(pending, shell, terminal)
}
