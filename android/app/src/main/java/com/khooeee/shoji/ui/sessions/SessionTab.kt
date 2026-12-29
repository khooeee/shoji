package com.khooeee.shoji.ui.sessions

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** One tab, drawn like the ones in a filing cabinet. Tabs share their side walls. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SessionTab(
    label: String,
    selected: Boolean,
    idle: Boolean,
    isDragging: Boolean,
    drawLeadingEdge: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val stroke = 1.dp
    val background = if (selected || isDragging) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val outline = MaterialTheme.colorScheme.outline
    val titleColor = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .alpha(if (idle && !selected) 0.55f else 1f)
            .zIndex(when {
                isDragging -> 3f
                selected -> 2f
                else -> 1f
            })
            .then(dragHandleModifier)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                // Press and hold drags the tab, as on the first screen.
                onDoubleClick = onRename,
            )
            .focusProperties { canFocus = false },
    ) {
        // Keep fill above the baseline so inactive tabs don't paint over the edge.
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = stroke)
                .background(color = background),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .drawBehind {
                    val strokePx = stroke.toPx()
                    val inset = strokePx / 2f
                    val path = Path()
                    if (drawLeadingEdge) {
                        path.moveTo(inset, size.height)
                        path.lineTo(inset, inset)
                        path.lineTo(size.width - inset, inset)
                    } else {
                        // Previous tab owns the shared wall; start along the top edge.
                        path.moveTo(0f, inset)
                        path.lineTo(size.width - inset, inset)
                    }
                    path.lineTo(size.width - inset, size.height)
                    drawPath(
                        path = path,
                        color = outline,
                        style = Stroke(width = strokePx),
                    )
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
