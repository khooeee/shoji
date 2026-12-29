package com.khooeee.shoji.ui.hosts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Where the arrow keys are on the first screen. Shoji keeps track itself, because Compose focus is
 * flaky on a cold start.
 */
class HostListSelection {
    var current by mutableStateOf<HostListItem?>(null)

    private var items = emptyList<HostListItem>()

    /** Call this with everything on the screen, top to bottom, each time it changes. */
    fun show(items: List<HostListItem>) {
        val index = this.items.indexOf(current)
        this.items = items
        if (current in items) return
        // When the selected row goes away, select the one that takes its place. Start on the first row.
        current = items.getOrNull(index.coerceAtLeast(1)) ?: items.lastOrNull()
    }

    fun move(by: Int) {
        current = items.getOrNull(items.indexOf(current) + by) ?: return
    }
}
