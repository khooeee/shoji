package com.khooeee.shoji.ui.hosts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.ui.components.ListRow
import com.khooeee.shoji.ui.components.MenuItem
import com.khooeee.shoji.ui.components.RowMenu

/** A server on the first screen. Tapping it opens a new session. */
@Composable
fun ServerRow(
    server: HostProfile,
    isSelected: Boolean,
    isMenuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListRow(
        icon = Icons.Outlined.Dns,
        title = server.title,
        subtitle = server.login,
        isSelected = isSelected,
        onClick = onOpen,
        modifier = modifier,
    ) {
        RowMenu(label = "Options for ${server.title}", isOpen = isMenuOpen, onOpenChange = onMenu) {
            MenuItem("Edit…", Icons.Outlined.Edit, onEdit)
            MenuItem("Delete…", Icons.Outlined.Delete, onDelete)
        }
    }
}
