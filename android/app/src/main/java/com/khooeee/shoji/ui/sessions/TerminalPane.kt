package com.khooeee.shoji.ui.sessions

import android.content.Context
import android.graphics.Typeface
import android.view.KeyEvent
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
import com.termux.view.TerminalViewClient

/**
 * Shows [terminal] and types into it. Give each terminal its own pane.
 *
 * [onShortcut] gets each key pressed with Ctrl, and whether Shift is down too. It returns whether it
 * did something with it.
 */
@Composable
fun TerminalPane(
    terminal: TerminalSession,
    sessionManager: SessionManager,
    extraKeys: ExtraKeysState,
    canTakeFocus: Boolean,
    onShortcut: (keyCode: Int, isShift: Boolean) -> Boolean,
    onOutput: () -> Unit,
    onView: (TerminalView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme by rememberUpdatedState(LocalTerminalTheme.current)
    val mayFocus by rememberUpdatedState(canTakeFocus)
    val shortcut by rememberUpdatedState(onShortcut)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val view = terminalView(context)
            val base = AppTerminalClients(
                context = context,
                terminalView = view,
                onFinished = sessionManager::onTerminalFinished,
                onTitle = { sessionManager.onTitleChanged(terminal) },
                onTerminalChanged = {
                    sessionManager.onTerminalActivity(terminal)
                    onOutput()
                },
                extraKeys = extraKeys,
            )
            view.setTerminalViewClient(object : TerminalViewClient by base {
                override fun onEmulatorSet() {
                    applyTerminalScheme(terminal, theme)
                    base.onEmulatorSet()
                    if (mayFocus) view.requestFocus()
                }

                override fun onKeyDown(keyCode: Int, e: KeyEvent, session: TerminalSession): Boolean {
                    val isCtrl = e.isCtrlPressed || base.readControlKey()
                    val isShift = e.isShiftPressed || base.readShiftKey()
                    if (!isCtrl || !shortcut(keyCode, isShift)) return base.onKeyDown(keyCode, e, session)
                    extraKeys.consumeOneShot()
                    return true
                }
            })
            terminal.updateTerminalSessionClient(base)
            view.attachSession(terminal)
            view
        },
        update = { view ->
            onView(view)
            // The find field and the dialogs keep the focus while they are open.
            if (canTakeFocus && !view.hasFocus()) view.requestFocus()
        },
    )
}

private fun terminalView(context: Context) = TerminalView(context, null).apply {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    setTextSize(TerminalPreferences(context).fontSizeSp)
    setTypeface(Typeface.MONOSPACE)
    isFocusable = true
    isFocusableInTouchMode = true
    // Otherwise Android draws a dark wash over the terminal when it gets the focus from a keyboard.
    defaultFocusHighlightEnabled = false
}
