package com.khooeee.shoji.ui.hosts

/** Something on the first screen that the arrow keys can reach. */
sealed interface HostListItem {
    data object Add : HostListItem

    data class Session(val id: String) : HostListItem

    data class Server(val id: String) : HostListItem
}
