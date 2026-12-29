package com.khooeee.shoji.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableScope

/**
 * Rows on one rounded card, with a title above it. Each of [ids] stands for a row, and rows can be
 * dragged to another place by the handle in [ReorderableScope].
 */
@Composable
fun <Id> RowGroup(
    title: String,
    ids: List<Id>,
    onMove: (from: Int, to: Int) -> Unit,
    row: @Composable ReorderableScope.(Id) -> Unit,
) {
    // The column holds on to the first one it gets, until the rows change.
    val move by rememberUpdatedState(onMove)
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            ReorderableColumn(list = ids, onSettle = { from, to -> move(from, to) }) { index, id, _ ->
                key(id) {
                    Column {
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(start = 56.dp),
                            )
                        }
                        row(id)
                    }
                }
            }
        }
    }
}
