package com.khooeee.shoji.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.khooeee.shoji.ssh.ServerIdentity
import com.khooeee.shoji.ssh.ServerTrust

/** Asks about a server seen for the first time, or warns that a known one has changed. */
@Composable
fun ServerTrustDialog(question: ServerTrust.Question) {
    val shown = question.shown
    val saved = question.saved
    val trust = { question.reply(true) }
    val refuse = { question.reply(false) }

    AlertDialog(
        onDismissRequest = refuse,
        // A stray tap shouldn't answer a security question.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (saved == null) "New server" else "Warning: server changed") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                if (saved == null) {
                    Text("This is the first time Shoji connects to ${shown.address}. Check that this is your server's fingerprint.")
                    Fingerprint("Fingerprint", shown)
                } else {
                    Text(
                        "${shown.address} has a different identity than last time. It may have been " +
                            "reinstalled, or someone may be posing as it. Your password hasn't been sent.",
                    )
                    Fingerprint("Last time", saved)
                    Fingerprint("Now", shown)
                }
            }
        },
        // The filled button is the safe choice: trusting a new server is normal, a changed one isn't.
        confirmButton = {
            if (saved == null) {
                Button(onClick = trust) { Text("Trust and connect") }
            } else {
                Button(onClick = refuse) { Text("Don't connect") }
            }
        },
        dismissButton = {
            if (saved == null) {
                TextButton(onClick = refuse) { Text("Cancel") }
            } else {
                TextButton(onClick = trust) { Text("Trust new identity") }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun Fingerprint(label: String, identity: ServerIdentity) {
    Column {
        Text("$label (${identity.algorithm})", style = MaterialTheme.typography.labelMedium)
        Text(
            identity.fingerprint,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
