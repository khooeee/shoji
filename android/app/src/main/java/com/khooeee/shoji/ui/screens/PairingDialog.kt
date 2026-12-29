package com.khooeee.shoji.ui.screens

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.pairing.Pairing
import com.khooeee.shoji.pairing.PairingCode
import com.khooeee.shoji.pairing.PairingProblem
import com.khooeee.shoji.pairing.TypedServer
import com.khooeee.shoji.ui.components.PairingField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Adds a server in two steps: ask the machine whether it waits to pair, then give it the code it shows. */
@Composable
fun PairingDialog(
    onDismiss: () -> Unit,
    onEnterByHand: (TypedServer?) -> Unit,
    onPair: suspend (Pairing, PairingCode) -> HostProfile,
    onPaired: (HostProfile) -> Unit,
) {
    var typedServer by remember { mutableStateOf("") }
    var typedCode by remember { mutableStateOf("") }
    /** Set once a machine is ready to pair, which leads to the second step. */
    var pairing by remember { mutableStateOf<Pairing?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val server = TypedServer.read(typedServer)
    val code = PairingCode.read(typedCode)
    val ready = pairing
    val canGoOn = !isBusy && if (ready == null) server != null else code != null

    suspend fun askMachine() {
        if (ready == null) {
            server?.let { pairing = Pairing.begin(it) }
        } else {
            code?.let { onPaired(onPair(ready, it)) }
        }
    }

    fun goOn() {
        if (!canGoOn) return
        isBusy = true
        problem = null
        scope.launch {
            try {
                askMachine()
            } catch (e: CancellationException) {
                throw e
            } catch (e: PairingProblem) {
                problem = e.message
            } catch (e: Exception) {
                problem = "Couldn't pair: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                isBusy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // The user looks at another screen while typing, so a stray tap shouldn't close this.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (ready == null) "Add server" else "Enter code") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                if (ready == null) {
                    Text("On your Linux machine, run npm start in shoji/pair. Then type the server it shows.")
                    PairingField(
                        value = typedServer,
                        onValueChange = { typedServer = it },
                        label = "Server",
                        placeholder = "you@laptop.local",
                        keyboardType = KeyboardType.Email,
                        capitalization = KeyboardCapitalization.None,
                        isEnabled = !isBusy,
                        onEnter = ::goOn,
                    )
                } else {
                    Text("Type the code shown on ${ready.server.host}.")
                    PairingField(
                        value = typedCode,
                        onValueChange = { typedCode = it },
                        label = "Code",
                        placeholder = "XXXXX-XXXXX",
                        keyboardType = KeyboardType.Ascii,
                        capitalization = KeyboardCapitalization.Characters,
                        isEnabled = !isBusy,
                        onEnter = ::goOn,
                    )
                }
                problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (ready == null) {
                    TextButton(onClick = { onEnterByHand(server) }, enabled = !isBusy) { Text("Enter by hand") }
                }
            }
        },
        confirmButton = {
            Button(onClick = ::goOn, enabled = canGoOn) {
                Text(
                    when {
                        ready == null -> if (isBusy) "Looking…" else "Next"
                        else -> if (isBusy) "Pairing…" else "Pair"
                    },
                )
            }
        },
        dismissButton = {
            if (ready == null) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            } else {
                TextButton(
                    onClick = {
                        pairing = null
                        problem = null
                    },
                    enabled = !isBusy,
                ) { Text("Back") }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
