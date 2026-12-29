package com.khooeee.shoji.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.khooeee.shoji.data.HostProfile

/** One server in the list, with buttons to edit and delete it. */
@Composable
fun HostRow(
    host: HostProfile,
    selected: Boolean,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .zIndex(if (isDragging) 1f else 0f)
            .then(dragHandleModifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .focusProperties { canFocus = false }
                .background(
                    if (selected || isDragging) MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.surface,
                )
                .clickable(onClick = onOpen)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(host.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${host.username}@${host.host}:${host.port}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.focusProperties { canFocus = false },
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Edit")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.focusProperties { canFocus = false },
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}
