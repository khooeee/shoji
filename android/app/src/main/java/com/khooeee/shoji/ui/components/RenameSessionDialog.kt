package com.khooeee.shoji.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.khooeee.shoji.session.OpenSession

/** Asks for a new name for [session], other than those of the other [sessions]. */
@Composable
fun RenameSessionDialog(
    session: OpenSession,
    sessions: List<OpenSession>,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
) {
    var name by remember(session.id) {
        mutableStateOf(TextFieldValue(session.title, selection = TextRange(0, session.title.length)))
    }
    val focus = remember { FocusRequester() }
    val trimmed = name.text.trim()
    val isTaken = sessions.any { it.id != session.id && it.title.equals(trimmed, ignoreCase = true) }
    val canRename = trimmed.isNotEmpty() && !isTaken

    fun rename() {
        if (canRename) onRename(trimmed)
    }

    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Session") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                isError = isTaken,
                supportingText = if (isTaken) {
                    { Text("That name already exists. Choose another one.") }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { rename() }),
                colors = hostFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onPreviewKeyEvent { event ->
                        val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                        if (isEnter && event.type == KeyEventType.KeyDown) rename()
                        isEnter
                    },
            )
        },
        confirmButton = { Button(onClick = ::rename, enabled = canRename) { Text("Rename") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
