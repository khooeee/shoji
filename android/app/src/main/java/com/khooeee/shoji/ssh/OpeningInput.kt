package com.khooeee.shoji.ssh

import com.khooeee.shoji.ui.theme.TerminalTheme

/**
 * What Shoji types into a new shell: the host's start command, then the light/dark hint for
 * command-line tools. The hint is typed because servers rarely accept it as an SSH variable.
 */
fun openingInput(startCommand: String?, theme: TerminalTheme): String = buildString {
    startCommand?.trim()?.takeIf { it.isNotEmpty() }?.let { appendLine(it) }
    append(theme.shellExportCommand())
}
