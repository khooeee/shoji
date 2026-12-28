package com.khooeee.shoji.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.khooeee.shoji.ssh.DeviceKey
import com.khooeee.shoji.ssh.authorizedKeysLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Copies this device's public key, and explains where it goes on the server. */
@Composable
fun CopyPublicKey() {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf("Copy public key") }
    var problem by remember { mutableStateOf<String?>(null) }

    fun copy() {
        scope.launch {
            try {
                val line = withContext(Dispatchers.IO) { authorizedKeysLine(DeviceKey.loadOrCreate().public) }
                clipboard.setText(AnnotatedString(line))
                label = "Public key copied"
                problem = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = "Couldn't make a key: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    Column {
        OutlinedButton(
            onClick = { copy() },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(label)
        }
        Text(
            problem ?: "Add it as a new line in ~/.ssh/authorized_keys on the server. " +
                "The private key is made on this device and can't leave it.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
