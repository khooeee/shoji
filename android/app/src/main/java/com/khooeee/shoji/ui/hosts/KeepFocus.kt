package com.khooeee.shoji.ui.hosts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalView
import com.khooeee.shoji.ui.awaitWindowFocus

/** Gives [focus] the keyboard each time it [isWanted] again, such as after a dialog closes. */
@Composable
fun KeepFocus(focus: FocusRequester, isWanted: Boolean) {
    val view = LocalView.current
    LaunchedEffect(isWanted) {
        if (!isWanted) return@LaunchedEffect
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        awaitWindowFocus(view)
        repeat(10) {
            withFrameNanos { }
            try {
                focus.requestFocus()
                return@LaunchedEffect
            } catch (_: IllegalStateException) {
                // Not attached yet.
            }
        }
    }
}
