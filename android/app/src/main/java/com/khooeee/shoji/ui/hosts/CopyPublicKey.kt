package com.khooeee.shoji.ui.hosts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.ssh.DeviceKey
import com.khooeee.shoji.ssh.authorizedKeysLine
import com.khooeee.shoji.ui.forms.FormButton
import com.khooeee.shoji.ui.forms.FormProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A row of a form that copies this device's public key. */
@Composable
fun CopyPublicKey() {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf("Copy Public Key") }
    var problem by remember { mutableStateOf<String?>(null) }

    fun copy() {
        scope.launch {
            try {
                val line = withContext(Dispatchers.IO) { authorizedKeysLine(DeviceKey.loadOrCreate().public) }
                clipboard.setText(AnnotatedString(line))
                label = "Public Key Copied"
                problem = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = "Couldn't make a key: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    FormButton(label, Icons.Outlined.Key, onClick = ::copy)
    problem?.let { Box(Modifier.padding(bottom = 12.dp)) { FormProblem(it) } }
}
