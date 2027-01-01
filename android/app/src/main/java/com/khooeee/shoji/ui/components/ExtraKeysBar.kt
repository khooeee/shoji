package com.khooeee.shoji.ui.components

import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.khooeee.shoji.terminal.ExtraKeysState
import com.termux.view.TerminalView

private val navKeys = listOf(
    "←" to KeyEvent.KEYCODE_DPAD_LEFT,
    "↑" to KeyEvent.KEYCODE_DPAD_UP,
    "↓" to KeyEvent.KEYCODE_DPAD_DOWN,
    "→" to KeyEvent.KEYCODE_DPAD_RIGHT,
    "HOME" to KeyEvent.KEYCODE_MOVE_HOME,
    "END" to KeyEvent.KEYCODE_MOVE_END,
    "PGUP" to KeyEvent.KEYCODE_PAGE_UP,
    "PGDN" to KeyEvent.KEYCODE_PAGE_DOWN,
)

@Composable
fun ExtraKeysBar(
    state: ExtraKeysState,
    terminalView: TerminalView?,
    modifier: Modifier = Modifier,
) {
    @Composable
    fun keyButton(label: String, keyCode: Int) {
        ExtraKeyButton(label = label, onClick = {
            sendKey(terminalView, keyCode)
            state.consumeOneShot()
        })
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .focusProperties { canFocus = false },
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            keyButton("ESC", KeyEvent.KEYCODE_ESCAPE)
            keyButton("TAB", KeyEvent.KEYCODE_TAB)
            ExtraKeyButton(label = "PASTE", onClick = {
                terminalView?.currentSession?.onPasteTextFromClipboard()
                state.consumeOneShot()
            })
            ExtraKeyButton(label = "CTRL", active = state.ctrl, onClick = state::toggleCtrl)
            ExtraKeyButton(label = "ALT", active = state.alt, onClick = state::toggleAlt)
            ExtraKeyButton(label = "SHIFT", active = state.shift, onClick = state::toggleShift)
            for ((label, keyCode) in navKeys) keyButton(label, keyCode)
        }
    }
}

@Composable
private fun ExtraKeyButton(
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    val background = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = content,
        ),
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .focusProperties { canFocus = false },
    )
}

private fun sendKey(terminalView: TerminalView?, keyCode: Int) {
    val view = terminalView ?: return
    val now = System.currentTimeMillis()
    fun event(action: Int) = KeyEvent(now, now, action, keyCode, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0)
    view.onKeyDown(keyCode, event(KeyEvent.ACTION_DOWN))
    view.onKeyUp(keyCode, event(KeyEvent.ACTION_UP))
    if (!view.hasFocus()) view.requestFocus()
}
