package com.khooeee.shoji.ui

import android.view.View
import android.view.ViewTreeObserver
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Returns once the window that shows [view] has the focus, such as after a dialog closes. */
suspend fun awaitWindowFocus(view: View) {
    if (view.hasWindowFocus()) return
    suspendCancellableCoroutine { cont ->
        val listener = object : ViewTreeObserver.OnWindowFocusChangeListener {
            override fun onWindowFocusChanged(hasFocus: Boolean) {
                if (!hasFocus) return
                view.viewTreeObserver.removeOnWindowFocusChangeListener(this)
                if (cont.isActive) cont.resume(Unit)
            }
        }
        view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        cont.invokeOnCancellation {
            view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
        }
        if (view.hasWindowFocus()) {
            view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
            if (cont.isActive) cont.resume(Unit)
        }
    }
}
