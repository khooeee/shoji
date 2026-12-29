package com.khooeee.shoji.ui.hosts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.data.SignIn

/** Switches between signing in with a password and with this device's key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInChoice(selected: SignIn, onSelect: (SignIn) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = SegmentedButtonDefaults.colors(
        activeContainerColor = scheme.primary,
        activeContentColor = scheme.onPrimary,
        activeBorderColor = scheme.outline,
        inactiveContainerColor = scheme.surface,
        inactiveContentColor = scheme.onSurface,
        inactiveBorderColor = scheme.outline,
    )
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        SignIn.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, SignIn.entries.size),
                colors = colors,
            ) {
                Text(option.name)
            }
        }
    }
}
