package com.khooeee.shoji.ui.hosts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.ui.components.TypewriterBrandTitle

/** The app's name, and the button that adds a server. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostListTopBar(isAddSelected: Boolean, onAdd: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    TopAppBar(
        title = { TypewriterBrandTitle() },
        actions = {
            OutlinedIconButton(
                onClick = onAdd,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                colors = IconButtonDefaults.outlinedIconButtonColors(
                    containerColor = if (isAddSelected) scheme.primary else scheme.surface,
                    contentColor = if (isAddSelected) scheme.onPrimary else scheme.onSurface,
                ),
                // With the bar's own 4 dp, this lines up with the rows below.
                modifier = Modifier
                    .padding(end = 12.dp)
                    .focusProperties { canFocus = false },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Server")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = scheme.surfaceDim,
            scrolledContainerColor = scheme.surfaceDim,
        ),
    )
}
