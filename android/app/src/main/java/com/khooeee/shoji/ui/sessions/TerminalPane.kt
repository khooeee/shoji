package com.khooeee.shoji.ui.sessions

import android.content.Context
import android.graphics.Typeface
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.khooeee.shoji.data.TerminalPreferences
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.terminal.AppTerminalClients
import com.khooeee.shoji.terminal.ExtraKeysState
import com.khooeee.shoji.ui.theme.LocalTerminalTheme
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView

/**
 * Shows [terminal] and types into it. Give each terminal its own pane.
 *
 * [onKey] gets each key before the shell does, and returns whether it did something with it.
 */
@Composable
fun TerminalPane(
    terminal: TerminalSession,
    sessionManager: SessionManager,
    extraKeys: ExtraKeysState,
    canTakeFocus: Boolean,
    onKey: (keyCode: Int, isCtrl: Boolean, isShift: Boolean) -> Boolean,
    onView: (TerminalView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme by rememberUpdatedState(LocalTerminalTheme.current)
    val mayFocus by rememberUpdatedState(canTakeFocus)
    val handleKey by rememberUpdatedState(onKey)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val preferences = TerminalPreferences(context)
            val view = terminalView(context, preferences.fontSizeSp)
            val clients = AppTerminalClients(
                context = context,
                terminalView = view,
                preferences = preferences,
                extraKeys = extraKeys,
                onKey = { keyCode, isCtrl, isShift -> handleKey(keyCode, isCtrl, isShift) },
                onEmulatorReady = {
                    applyTerminalScheme(terminal, theme)
                    if (mayFocus) view.requestFocus()
                },
                onFinished = sessionManager::onTerminalFinished,
                onTitle = { sessionManager.onTitleChanged(terminal) },
                onTerminalChanged = { sessionManager.onTerminalActivity(terminal) },
            )
            view.setTerminalViewClient(clients)
            terminal.updateTerminalSessionClient(clients)
            view.attachSession(terminal)
            view
        },
        update = { view ->
            onView(view)
            // The rename dialog keeps the focus while it is open.
            if (canTakeFocus && !view.hasFocus()) view.requestFocus()
        },
    )
}

private fun terminalView(context: Context, fontSizeSp: Int) = TerminalView(context, null).apply {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    setTextSize(fontSizeSp)
    setTypeface(Typeface.MONOSPACE)
    isFocusable = true
    isFocusableInTouchMode = true
    // Otherwise Android draws a dark wash over the terminal when it gets the focus from a keyboard.
    defaultFocusHighlightEnabled = false
}
