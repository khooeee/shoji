package com.khooeee.shoji.ui.hosts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.pairing.Pairing
import com.khooeee.shoji.pairing.PairingCode
import com.khooeee.shoji.pairing.TypedServer
import com.khooeee.shoji.ui.forms.FormButton
import com.khooeee.shoji.ui.forms.FormGroup

/** Adds a server in two steps: ask the machine whether it waits to pair, then give it the code it shows. */
@Composable
fun PairingFlow(
    onDismiss: () -> Unit,
    onEnterByHand: (TypedServer?) -> Unit,
    onPair: suspend (Pairing, PairingCode) -> HostProfile,
    onPaired: (HostProfile) -> Unit,
) {
    var typedServer by remember { mutableStateOf("") }
    /** Set once a machine is ready to pair, which leads to the second step. */
    var pairing by remember { mutableStateOf<Pairing?>(null) }
    val ready = pairing

    if (ready == null) {
        val server = TypedServer.read(typedServer)
        PairingStep(
            title = "Add Server",
            label = "Server",
            placeholder = "you@laptop.local",
            help = "On your Linux machine, run npm start in shoji/pair. Then type the server it shows.",
            action = "Next",
            typed = typedServer,
            onTyped = { typedServer = it },
            keyboardType = KeyboardType.Email,
            capitalization = KeyboardCapitalization.None,
            isComplete = server != null,
            submit = { server?.let { pairing = Pairing.begin(it) } },
            onBack = onDismiss,
        ) { isBusy ->
            FormGroup {
                FormButton(
                    "Enter by Hand",
                    Icons.Outlined.Edit,
                    onClick = { onEnterByHand(server) },
                    isEnabled = !isBusy,
                )
            }
        }
    } else {
        var typedCode by remember { mutableStateOf("") }
        val code = PairingCode.read(typedCode)
        PairingStep(
            title = "Enter Code",
            label = "Code",
            placeholder = "XXXXX-XXXXX",
            help = "Type the code shown on ${ready.server.host}.",
            action = "Pair",
            typed = typedCode,
            onTyped = { typedCode = it },
            keyboardType = KeyboardType.Ascii,
            capitalization = KeyboardCapitalization.Characters,
            isComplete = code != null,
            submit = { code?.let { onPaired(onPair(ready, it)) } },
            onBack = { pairing = null },
            isLaterStep = true,
        )
    }
}
