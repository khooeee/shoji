package com.khooeee.shoji.ui.hosts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.pairing.PairingInvitation
import com.khooeee.shoji.pairing.PairingProblem
import com.khooeee.shoji.pairing.sound.listenForInvitation
import com.khooeee.shoji.ui.forms.FormGroup
import com.khooeee.shoji.ui.forms.FormProblem
import com.khooeee.shoji.ui.forms.FormScreen
import kotlinx.coroutines.CancellationException

/** Listens for the pairing sound from `npm start`, then passes the heard invitation back. */
@Composable
fun SoundPairingScreen(
    onHeard: (PairingInvitation) -> Unit,
    onBack: () -> Unit,
) {
    var level by remember { mutableFloatStateOf(0f) }
    var problem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            onHeard(listenForInvitation { level = it })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = PairingProblem.from(e, prefix = "Couldn't listen").message
        }
    }

    FormScreen(
        title = "Pair by Sound",
        onBack = onBack,
        isLaterStep = true,
    ) {
        FormGroup(
            footer = "On your Linux machine, run npm start in shoji/pair, then press Space to play the pairing sound.",
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    Icons.Outlined.GraphicEq,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                )
                Text("Listening for pairing sound", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(
                    progress = { level },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        problem?.let { FormProblem(it) }
    }
}
