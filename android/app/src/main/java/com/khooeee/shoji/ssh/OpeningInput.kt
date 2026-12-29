package com.khooeee.shoji.ssh

import com.khooeee.shoji.ui.theme.TerminalTheme

/**
 * What Shoji types into a new shell: the light/dark hint for command-line tools, then the host's start
 * command. The hint is typed because servers rarely accept it as an SSH variable. It goes first because
 * a start command such as tmux can bring back a running program, which would get the hint as input.
 */
fun openingInput(startCommand: String?, theme: TerminalTheme): String = buildString {
    append(theme.shellExportCommand())
    startCommand?.trim()?.takeIf { it.isNotEmpty() }?.let { appendLine(it) }
}
