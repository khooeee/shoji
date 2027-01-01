package com.khooeee.shoji.ui.hosts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.ui.components.ListRow
import com.khooeee.shoji.ui.components.MenuItem
import com.khooeee.shoji.ui.components.RowMenu
import com.khooeee.shoji.ui.components.SessionStatus

/** An open session on the first screen. */
@Composable
fun SessionRow(
    session: OpenSession,
    isSelected: Boolean,
    isMenuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = SessionStatus.of(session)
    ListRow(
        icon = status.icon,
        title = session.title,
        subtitle = status.text,
        isSelected = isSelected,
        onClick = onOpen,
        modifier = modifier,
    ) {
        RowMenu(label = "Options for ${session.title}", isOpen = isMenuOpen, onOpenChange = onMenu) {
            MenuItem("Rename…", Icons.Outlined.Edit, onRename)
            MenuItem("Close Session", Icons.Default.Close, onClose)
        }
    }
}
