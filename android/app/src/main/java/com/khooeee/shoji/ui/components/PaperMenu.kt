package com.khooeee.shoji.ui.components

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties

// Leaves the on-screen keyboard up, so the terminal behind the menu keeps its size.
private val keepsKeyboard = PopupProperties(flags = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)

/** A menu with an outline, because shadows are hard to see on the Daylight's display. */
@Composable
fun PaperMenu(isOpen: Boolean, onDismiss: () -> Unit, items: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = isOpen,
        onDismissRequest = onDismiss,
        properties = keepsKeyboard,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        content = items,
    )
}
