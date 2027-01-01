package com.khooeee.shoji.terminal

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * True when the soft keyboard panel is actually on screen.
 *
 * [WindowInsets.isImeVisible] can be true with a hardware keyboard even when no soft
 * keyboard UI is shown; require a tall IME inset instead.
 */
@Composable
fun rememberSoftKeyboardVisible(): Boolean {
    val density = LocalDensity.current
    val minHeightPx = remember(density) { with(density) { 100.dp.roundToPx() } }
    return WindowInsets.ime.getBottom(density) >= minHeightPx
}
