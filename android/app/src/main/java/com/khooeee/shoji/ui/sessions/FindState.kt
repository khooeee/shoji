package com.khooeee.shoji.ui.sessions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import com.termux.terminal.TerminalBuffer.SearchMatch
import com.termux.terminal.TerminalSession

/** What the user looks for in the scrollback, and which match is on screen. */
class FindState {
    var isOpen by mutableStateOf(false)
        private set
    var query by mutableStateOf(TextFieldValue(""))
        private set
    var matches by mutableStateOf<List<SearchMatch>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set

    /** Changes when there is new output to look through. */
    var revision by mutableIntStateOf(0)
        private set

    val match: SearchMatch? get() = matches.getOrNull(index)

    fun open() {
        isOpen = true
    }

    fun close() {
        isOpen = false
        matches = emptyList()
        index = 0
    }

    fun type(text: TextFieldValue) {
        query = text
        index = 0
    }

    /** Goes to a later match, or an earlier one, going around at the ends. */
    fun move(by: Int) {
        if (matches.isNotEmpty()) index = (index + by).mod(matches.size)
    }

    fun outputChanged() {
        if (isOpen) revision++
    }

    fun search(terminal: TerminalSession?) {
        val screen = terminal?.emulator?.screen
        matches = if (isOpen && query.text.isNotEmpty() && screen != null) {
            screen.findAll(query.text, false).toList()
        } else {
            emptyList()
        }
        index = index.coerceIn(0, matches.lastIndex.coerceAtLeast(0))
    }
}
