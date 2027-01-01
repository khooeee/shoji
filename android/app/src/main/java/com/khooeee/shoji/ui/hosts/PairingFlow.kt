package com.khooeee.shoji.ui.hosts

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.ContextCompat
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.pairing.MachineSearch
import com.khooeee.shoji.pairing.Pairing
import com.khooeee.shoji.pairing.PairingCode
import com.khooeee.shoji.pairing.PairingInvitation
import com.khooeee.shoji.pairing.PairingProblem
import com.khooeee.shoji.pairing.TypedServer
import com.khooeee.shoji.ui.forms.FormButton
import com.khooeee.shoji.ui.forms.FormGroup
import kotlinx.coroutines.CancellationException

private sealed interface PairingScreen {
    data object Server : PairingScreen
    data object Listening : PairingScreen
    data class Code(val pairing: Pairing) : PairingScreen
    data class Address(val invitation: PairingInvitation) : PairingScreen
}

/**
 * Adds a server in two steps: ask the machine whether it waits to pair, then give it the code it
 * shows. Hearing the machine's pairing sound does both.
 */
@Composable
fun PairingFlow(
    onDismiss: () -> Unit,
    onEnterByHand: (TypedServer?) -> Unit,
    onPair: suspend (Pairing, PairingCode) -> HostProfile,
    onPaired: (HostProfile) -> Unit,
) {
    val context = LocalContext.current
    var typedServer by remember { mutableStateOf("") }
    var screen by remember { mutableStateOf<PairingScreen>(PairingScreen.Server) }
    var heardInvitation by remember { mutableStateOf<PairingInvitation?>(null) }
    var isPairingHeard by remember { mutableStateOf(false) }
    var heardProblem by remember { mutableStateOf<String?>(null) }

    val requestMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            heardProblem = null
            screen = PairingScreen.Listening
        } else {
            heardProblem = "Shoji isn't allowed to use the microphone. Turn it on in Settings, or type the server."
        }
    }

    fun startListening() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            heardProblem = null
            screen = PairingScreen.Listening
        } else {
            requestMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(heardInvitation) {
        val invitation = heardInvitation ?: return@LaunchedEffect
        isPairingHeard = true
        heardProblem = null
        try {
            when (val outcome = MachineSearch(invitation.servers).run()) {
                is MachineSearch.Outcome.Ready -> onPaired(onPair(outcome.pairing, invitation.code))
                MachineSearch.Outcome.NotFound -> screen = PairingScreen.Address(invitation)
                is MachineSearch.Outcome.Failed -> heardProblem = outcome.message
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PairingProblem) {
            heardProblem = e.message
        } catch (e: Exception) {
            heardProblem = "Couldn't pair: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            isPairingHeard = false
            heardInvitation = null
        }
    }

    when (val current = screen) {
        PairingScreen.Server -> {
            val server = TypedServer.read(typedServer)
            PairingStep(
                title = "Add Server",
                label = "Server",
                placeholder = "you@laptop.local",
                help = "On your Linux machine, run npm start in shoji/pair. Then pair by sound or type the server it shows.",
                action = "Next",
                typed = typedServer,
                onTyped = { typedServer = it },
                keyboardType = KeyboardType.Email,
                capitalization = KeyboardCapitalization.None,
                isComplete = server != null,
                submit = { server?.let { screen = PairingScreen.Code(Pairing.begin(it)) } },
                onBack = onDismiss,
                externalBusy = isPairingHeard,
                externalProblem = heardProblem,
                onClearExternalProblem = { heardProblem = null },
                above = { isBusy ->
                    FormGroup {
                        FormButton(
                            "Pair by Sound",
                            Icons.Outlined.GraphicEq,
                            onClick = ::startListening,
                            isEnabled = !isBusy,
                        )
                    }
                },
                below = { isBusy ->
                    FormGroup {
                        FormButton(
                            "Enter by Hand",
                            Icons.Outlined.Edit,
                            onClick = { onEnterByHand(server) },
                            isEnabled = !isBusy,
                        )
                    }
                },
            )
        }

        PairingScreen.Listening -> SoundPairingScreen(
            onHeard = { invitation ->
                invitation.bestServer?.let { typedServer = it }
                heardInvitation = invitation
                screen = PairingScreen.Server
            },
            onBack = { screen = PairingScreen.Server },
        )

        is PairingScreen.Code -> {
            var typedCode by remember(current.pairing) { mutableStateOf("") }
            val code = PairingCode.read(typedCode)
            PairingStep(
                title = "Enter Code",
                label = "Code",
                placeholder = "XXXXX-XXXXX",
                help = "Type the code shown on ${current.pairing.server.host}.",
                action = "Pair",
                typed = typedCode,
                onTyped = { typedCode = it },
                keyboardType = KeyboardType.Ascii,
                capitalization = KeyboardCapitalization.Characters,
                isComplete = code != null,
                submit = { code?.let { onPaired(onPair(current.pairing, it)) } },
                onBack = { screen = PairingScreen.Server },
                isLaterStep = true,
            )
        }

        is PairingScreen.Address -> {
            val invitation = current.invitation
            var typedAddress by remember(invitation) { mutableStateOf("${invitation.username}@") }
            val entry = TypedServer.read(typedAddress, defaultPort = invitation.port)
            PairingStep(
                title = "Enter Server",
                label = "Server",
                placeholder = "${invitation.username}@example.com",
                help = "Shoji has the code, but can't find the machine from here. Type the address you use to reach it.",
                action = "Pair",
                typed = typedAddress,
                onTyped = { typedAddress = it },
                keyboardType = KeyboardType.Email,
                capitalization = KeyboardCapitalization.None,
                isComplete = entry != null,
                submit = {
                    entry?.let {
                        val pairing = Pairing.begin(it)
                        onPaired(onPair(pairing, invitation.code))
                    }
                },
                onBack = { screen = PairingScreen.Server },
                isLaterStep = true,
            )
        }
    }
}
