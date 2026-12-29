package com.khooeee.shoji.ui.hosts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.data.HostRepository
import com.khooeee.shoji.data.SignIn
import com.khooeee.shoji.pairing.TypedServer
import com.khooeee.shoji.ui.forms.FormDivider
import com.khooeee.shoji.ui.forms.FormField
import com.khooeee.shoji.ui.forms.FormGroup
import com.khooeee.shoji.ui.forms.FormScreen

/**
 * A form to change [server], or to add a new one that starts with what the user [typed] to pair.
 *
 * [onSave] gets a password only when the user typed one. Without it, a saved one stays.
 */
@Composable
fun ServerEditor(
    server: HostProfile?,
    typed: TypedServer?,
    hasPassword: Boolean,
    onDismiss: () -> Unit,
    onSave: (HostProfile, password: String?) -> Unit,
) {
    var name by remember { mutableStateOf(server?.name.orEmpty()) }
    var address by remember { mutableStateOf(server?.host ?: typed?.host.orEmpty()) }
    var port by remember {
        val current = server?.port ?: typed?.port ?: 22
        mutableStateOf(if (current == 22) "" else current.toString())
    }
    var username by remember { mutableStateOf(server?.username ?: typed?.username.orEmpty()) }
    var signIn by remember { mutableStateOf(server?.signIn ?: SignIn.Password) }
    var password by remember { mutableStateOf("") }
    var startCommand by remember { mutableStateOf(server?.startupCommand.orEmpty()) }
    val focus = remember { FocusRequester() }

    val portNumber = if (port.isEmpty()) 22 else port.toIntOrNull() ?: 0
    val isComplete = address.isNotBlank() && username.isNotBlank() && portNumber in 1..65535

    fun save() {
        if (!isComplete) return
        val entered = HostProfile(
            id = server?.id ?: HostRepository.newId(),
            name = name.trim(),
            host = address.trim(),
            port = portNumber,
            username = username.trim(),
            signIn = signIn,
            startupCommand = startCommand.trim().ifEmpty { null },
        )
        onSave(entered, password.takeIf { signIn == SignIn.Password && it.isNotEmpty() })
    }

    FormScreen(
        title = if (server == null) "New Server" else "Edit Server",
        action = "Save",
        canGoOn = isComplete,
        onAction = ::save,
        onBack = onDismiss,
    ) {
        LaunchedEffect(Unit) { focus.requestFocus() }
        FormGroup {
            FormField(
                "Name", name, { name = it }, "Optional", ::save,
                capitalization = KeyboardCapitalization.Words,
                focus = focus,
            )
            FormDivider()
            FormField("Address", address, { address = it }, "example.com", ::save, KeyboardType.Uri)
            FormDivider()
            FormField(
                "Port", port, { port = it.filter(Char::isDigit).take(5) }, "22", ::save,
                KeyboardType.Number,
            )
            FormDivider()
            FormField("Username", username, { username = it }, "Required", ::save)
        }
        when (signIn) {
            SignIn.Password -> FormGroup(
                footer = "The password is kept encrypted on this device. " +
                    if (hasPassword) "Leave it empty to keep the saved one." else "Without one, Shoji asks each time.",
            ) {
                SignInChoice(selected = signIn, onSelect = { signIn = it })
                FormDivider()
                FormField(
                    "Password", password, { password = it }, if (hasPassword) "Saved" else "Optional", ::save,
                    KeyboardType.Password,
                )
            }

            SignIn.Key -> FormGroup(
                footer = "Add the public key as a new line in ~/.ssh/authorized_keys on the server. " +
                    "The private key is made on this device and can't leave it.",
            ) {
                SignInChoice(selected = signIn, onSelect = { signIn = it })
                FormDivider()
                CopyPublicKey()
            }
        }
        FormGroup(
            footer = "Runs each time Shoji connects. tmux new -As session brings you back to where you were, " +
                "if the server has tmux.",
        ) {
            FormField(
                "Start Command", startCommand, { startCommand = it }, "Optional", ::save,
                menu = { StartCommandMenu(onChoose = { startCommand = it }) },
            )
        }
    }
}
