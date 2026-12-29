package com.khooeee.shoji.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties

/** The ⋮ button at the end of a row, and the menu it opens. */
@Composable
fun RowMenu(
    label: String,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    items: @Composable ColumnScope.() -> Unit,
) {
    Box {
        IconButton(
            onClick = { onOpenChange(true) },
            modifier = Modifier.focusProperties { canFocus = false },
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = label)
        }
        PaperMenu(isOpen = isOpen, onDismiss = { onOpenChange(false) }, items = items)
    }
}
