package com.khooeee.shoji.ui.hosts

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.khooeee.shoji.ui.components.MenuItem
import com.khooeee.shoji.ui.components.PaperMenu

private val suggestions = listOf("tmux new -As session")

/** The arrow at the end of the Start Command field, and the ready-made commands it offers. */
@Composable
fun StartCommandMenu(onChoose: (String) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Suggested start commands")
        }
        PaperMenu(isOpen = isOpen, onDismiss = { isOpen = false }) {
            suggestions.forEach { command ->
                MenuItem(command, Icons.Outlined.Terminal, onClick = {
                    isOpen = false
                    onChoose(command)
                })
            }
        }
    }
}
