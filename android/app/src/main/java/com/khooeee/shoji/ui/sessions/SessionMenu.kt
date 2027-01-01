package com.khooeee.shoji.ui.sessions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.ui.components.MenuItem
import com.khooeee.shoji.ui.components.SessionStatus

/**
 * What the menu under the session's name holds: the open sessions, and what to do with the [current]
 * one. New Session turns the menu into a list of servers.
 */
@Composable
fun SessionMenu(
    current: OpenSession,
    sessions: List<OpenSession>,
    servers: List<HostProfile>,
    onShow: (OpenSession) -> Unit,
    onOpen: (HostProfile) -> Unit,
    onRename: () -> Unit,
    onClose: () -> Unit,
) {
    var isChoosingServer by remember { mutableStateOf(false) }
    if (isChoosingServer) {
        MenuItem("New Session", Icons.AutoMirrored.Filled.ArrowBack, onClick = { isChoosingServer = false })
        GroupDivider()
        servers.forEach { server ->
            MenuItem(server.title, Icons.Outlined.Dns, onClick = { onOpen(server) }, subtitle = server.login)
        }
        return
    }

    sessions.forEach { session ->
        val status = SessionStatus.of(session)
        MenuItem(
            title = session.title,
            icon = status.icon,
            onClick = { onShow(session) },
            subtitle = status.text,
            trailingIcon = if (session.id == current.id) Icons.Default.Check else null,
        )
    }
    GroupDivider()
    if (servers.isNotEmpty()) {
        MenuItem(
            title = "New Session",
            icon = Icons.Default.Add,
            onClick = { isChoosingServer = true },
            trailingIcon = Icons.Default.ChevronRight,
        )
    }
    MenuItem("Rename…", Icons.Outlined.Edit, onRename)
    GroupDivider()
    MenuItem("Close Session", Icons.Default.Close, onClose)
}

@Composable
private fun GroupDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
