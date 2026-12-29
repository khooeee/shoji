package com.khooeee.shoji.ui.forms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.ui.components.PaperCard

/** Rows of a form on one card, with an explanation below it. Put a [FormDivider] between rows. */
@Composable
fun FormGroup(footer: String? = null, rows: @Composable ColumnScope.() -> Unit) {
    Column {
        PaperCard(Modifier.fillMaxWidth()) { Column(content = rows) }
        if (footer != null) {
            Text(
                footer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
    }
}
