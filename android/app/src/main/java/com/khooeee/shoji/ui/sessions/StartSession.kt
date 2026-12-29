package com.khooeee.shoji.ui.sessions

import com.khooeee.shoji.session.PendingOpen
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ssh.Login
import com.khooeee.shoji.ssh.ServerTrust
import com.khooeee.shoji.ssh.ShellTarget
import com.khooeee.shoji.ssh.SshShell
import com.khooeee.shoji.ssh.openingInput
import com.khooeee.shoji.terminal.NoOpTerminalSessionClient
import com.khooeee.shoji.ui.theme.TerminalTheme
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient

/** Opens a new session, which connects once its terminal is on screen, or connects an earlier one again. */
fun startSession(
    sessionManager: SessionManager,
    serverTrust: ServerTrust,
    pending: PendingOpen,
    login: Login,
    terminalTheme: TerminalTheme,
) {
    val server = pending.server
    val target = ShellTarget(
        host = server.host,
        port = server.port,
        username = server.username,
        login = login,
        openingInput = openingInput(server.startupCommand, terminalTheme),
    )
    if (pending.retry != null) {
        sessionManager.update(pending.retry.id, server)
        pending.retry.shell.retry(target)
        return
    }

    val shell = SshShell(target, serverTrust)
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
