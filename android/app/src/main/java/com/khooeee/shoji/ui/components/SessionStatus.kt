package com.khooeee.shoji.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.ssh.ShellState

/** A few words about a session to show under its name, and an icon that goes with them. */
class SessionStatus(val text: String, val icon: ImageVector) {
    companion object {
        /** How [session] is doing now. */
        @Composable
        fun of(session: OpenSession): SessionStatus {
            val state by session.shell.state.collectAsStateWithLifecycle()
            val shellTitle by session.shellTitle.collectAsStateWithLifecycle()
            return when (state) {
                ShellState.Connecting -> SessionStatus("Connecting…", Icons.Outlined.Sync)
                ShellState.Connected ->
                    SessionStatus(shellTitle.ifEmpty { session.server.login }, Icons.Outlined.Terminal)
                is ShellState.Failed -> SessionStatus("Not Connected", Icons.Outlined.WarningAmber)
            }
        }
    }
}
