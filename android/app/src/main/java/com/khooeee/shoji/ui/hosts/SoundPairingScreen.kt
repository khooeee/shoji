package com.khooeee.shoji.ui.hosts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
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
import com.khooeee.shoji.ui.components.PaperCard
import com.khooeee.shoji.ui.forms.FormProblem
import kotlinx.coroutines.CancellationException

/** Listens for the pairing sound from `npm start`, then passes the heard invitation back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundPairingScreen(
    onHeard: (PairingInvitation) -> Unit,
    onBack: () -> Unit,
) {
    var level by remember { mutableFloatStateOf(0f) }
    var problem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val invitation = listenForInvitation { level = it }
            onHeard(invitation)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PairingProblem) {
            problem = e.message
        } catch (e: Exception) {
            problem = "Couldn't listen: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    val pageColor = MaterialTheme.colorScheme.surfaceDim
    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = pageColor,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Pair by Sound", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = pageColor),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column {
                    PaperCard(Modifier.fillMaxWidth()) {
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
                    Text(
                        "On your Linux machine, run npm start in shoji/pair, then press Space to play the pairing sound.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    )
                }
                problem?.let { FormProblem(it) }
            }
        }
    }
}
