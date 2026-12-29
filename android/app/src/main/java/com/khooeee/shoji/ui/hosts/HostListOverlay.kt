package com.khooeee.shoji.ui.hosts

import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.pairing.TypedServer
import com.khooeee.shoji.session.OpenSession

/** A menu or dialog on top of the first screen. There is one at a time. */
sealed interface HostListOverlay {
    data class Menu(val item: HostListItem) : HostListOverlay

    data object Pairing : HostListOverlay

    /** Edits [server], or adds a new one that starts with what the user [typed] to pair. */
    data class Editor(val server: HostProfile?, val typed: TypedServer? = null) : HostListOverlay

    data class Delete(val server: HostProfile) : HostListOverlay

    data class Rename(val session: OpenSession) : HostListOverlay
}
