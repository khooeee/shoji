package com.khooeee.shoji.ui.sessions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.session.SessionManager
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** The open sessions as tabs on a line. The line leaves a gap below the active one. */
@Composable
fun SessionTabs(
    sessions: List<OpenSession>,
    activeId: String?,
    idleIds: Set<String>,
    sessionManager: SessionManager,
    onRename: (OpenSession) -> Unit,
) {
    var strip by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var gap by remember(activeId) { mutableStateOf<Rect?>(null) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        sessionManager.reorder(from.index, to.index)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { strip = it },
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .focusProperties { canFocus = false },
            contentPadding = PaddingValues(horizontal = 16.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            items(sessions, key = { it.id }) { session ->
                ReorderableItem(reorderState, key = session.id) { isDragging ->
                    val isActive = session.id == activeId
                    SessionTab(
                        label = session.title,
                        selected = isActive,
                        idle = session.id in idleIds,
                        isDragging = isDragging,
                        // Only the first tab draws its left wall. The others share the one before.
                        drawLeadingEdge = session.id == sessions.first().id,
                        onClick = { sessionManager.setActive(session.id) },
                        onRename = { onRename(session) },
                        dragHandleModifier = Modifier.longPressDraggableHandle(
                            onDragStarted = { sessionManager.setActive(session.id) },
                        ),
                        modifier = Modifier.onGloballyPositioned { tab ->
                            val line = strip
                            if (isActive && line != null && line.isAttached && tab.isAttached) {
                                gap = line.localBoundingBoxOf(tab)
                            }
                        },
                    )
                }
            }
        }
        BaseLine(gap, Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun BaseLine(gap: Rect?, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp),
    ) {
        fun line(from: Float, to: Float) {
            if (to > from) drawLine(color, Offset(from, center.y), Offset(to, center.y), strokeWidth = 1.dp.toPx())
        }
        line(0f, gap?.left ?: size.width)
        if (gap != null) line(gap.right, size.width)
    }
}
