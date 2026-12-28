package com.khooeee.shoji.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.data.HostRepository
import com.khooeee.shoji.data.SignIn
import com.khooeee.shoji.ui.components.CopyPublicKey
import com.khooeee.shoji.ui.components.SignInChoice

/** A form to add or change a host. A null password in [onSave] keeps the saved one. */
@Composable
fun HostEditorDialog(
    initial: HostProfile?,
    existingHosts: List<HostProfile>,
    loadPassword: suspend (String) -> String?,
    onDismiss: () -> Unit,
    onSave: (HostProfile, String?) -> Unit,
) {
    var name by remember {
        val initialName = initial?.name.orEmpty()
        mutableStateOf(
            TextFieldValue(
                text = initialName,
                selection = TextRange(0, initialName.length),
            ),
        )
    }
    var host by remember { mutableStateOf(initial?.host.orEmpty()) }
    var port by remember { mutableStateOf((initial?.port ?: 22).toString()) }
    var username by remember { mutableStateOf(initial?.username.orEmpty()) }
    var signIn by remember { mutableStateOf(initial?.signIn ?: SignIn.Password) }
    var startupCommand by remember { mutableStateOf(initial?.startupCommand.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var passwordLoaded by remember { mutableStateOf(initial == null) }
    val nameFocusRequester = remember { FocusRequester() }

    LaunchedEffect(initial?.id) {
        if (initial != null) {
            password = loadPassword(initial.id).orEmpty()
            passwordLoaded = true
        }
    }

    LaunchedEffect(Unit) {
        nameFocusRequester.requestFocus()
    }

    val trimmedName = name.text.trim()
    val nameTaken = trimmedName.isNotEmpty() &&
        existingHosts.any { other ->
            other.id != initial?.id && other.name.equals(trimmedName, ignoreCase = true)
        }

    val canSave = passwordLoaded &&
        trimmedName.isNotEmpty() &&
        !nameTaken &&
        host.isNotBlank() &&
        username.isNotBlank() &&
        port.toIntOrNull()?.let { it in 1..65535 } == true

    fun saveIfAllowed() {
        if (!canSave) return
        onSave(
            HostProfile(
                id = initial?.id ?: HostRepository.newId(),
                name = trimmedName,
                host = host.trim(),
                port = port.toInt(),
                username = username.trim(),
                signIn = signIn,
                startupCommand = startupCommand.trim().ifEmpty { null },
            ),
            password.takeIf { signIn == SignIn.Password },
        )
    }

    val saveOnEnterModifier = Modifier.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        if (event.key != Key.Enter && event.key != Key.NumPadEnter) {
            return@onPreviewKeyEvent false
        }
        saveIfAllowed()
        true
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.outline,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        cursorColor = MaterialTheme.colorScheme.onSurface,
        focusedLabelColor = MaterialTheme.colorScheme.onSurface,
        errorBorderColor = MaterialTheme.colorScheme.outline,
        errorLabelColor = MaterialTheme.colorScheme.onSurface,
        errorCursorColor = MaterialTheme.colorScheme.onSurface,
        errorSupportingTextColor = MaterialTheme.colorScheme.onSurface,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add host" else "Edit host") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    isError = nameTaken,
                    supportingText = if (nameTaken) {
                        { Text("That name already exists. Choose another one.") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveIfAllowed() }),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(nameFocusRequester)
                        .then(saveOnEnterModifier),
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Hostname / IP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveIfAllowed() }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().then(saveOnEnterModifier),
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit).take(5) },
                    label = { Text("Port") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { saveIfAllowed() }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().then(saveOnEnterModifier),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveIfAllowed() }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().then(saveOnEnterModifier),
                )
                SignInChoice(selected = signIn, onSelect = { signIn = it })
                when (signIn) {
                    SignIn.Password ->
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { saveIfAllowed() }),
                            colors = fieldColors,
                            supportingText = {
                                Text("Stored encrypted with Android Keystore. Leave blank to clear.")
                            },
                            modifier = Modifier.fillMaxWidth().then(saveOnEnterModifier),
                        )

                    SignIn.Key -> CopyPublicKey()
                }
                OutlinedTextField(
                    value = startupCommand,
                    onValueChange = { startupCommand = it },
                    label = { Text("Start command") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveIfAllowed() }),
                    colors = fieldColors,
                    supportingText = {
                        Text("Optional. Runs after connect (e.g. cd ~/code && tmux attach -t session || tmux new -s session).")
                    },
                    modifier = Modifier.fillMaxWidth().then(saveOnEnterModifier),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { saveIfAllowed() },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
