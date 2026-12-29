package com.khooeee.shoji.ssh

/** How a connection is doing. */
sealed interface ShellState {
    data object Connecting : ShellState

    data object Connected : ShellState

    /** The connection ended because of a problem, or never came up. The [reason] is for the user to read. */
    data class Failed(val reason: String) : ShellState
}
