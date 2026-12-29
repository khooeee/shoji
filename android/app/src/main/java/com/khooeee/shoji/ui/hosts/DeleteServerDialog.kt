package com.khooeee.shoji.ui.hosts

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.khooeee.shoji.data.HostProfile

/** Asks before a server and its saved password are gone. */
@Composable
fun DeleteServerDialog(server: HostProfile, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Server?") },
        text = {
            Text(
                "Remove “${server.title}” (${server.login})? Its saved password is deleted too. " +
                    "Open sessions stay open.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = { Button(onClick = onDelete) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
