package com.khooeee.shoji.ui.hosts

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ui.HostListViewModel
import com.khooeee.shoji.ui.components.RowGroup

/** The first screen: open sessions to go back to, and servers to open a new one on. */
@Composable
fun HostListScreen(
    viewModel: HostListViewModel,
    sessionManager: SessionManager,
    onShowTerminal: () -> Unit,
) {
    val sessions by sessionManager.sessions.collectAsStateWithLifecycle()
    /** Null until the saved servers have loaded. */
    val savedServers by viewModel.hosts.collectAsStateWithLifecycle()
    val servers = savedServers.orEmpty()
    val sessionItems = sessions.map { HostListItem.Session(it.id) }
    val serverItems = servers.map { HostListItem.Server(it.id) }
    val selection = viewModel.selection
    var overlay by remember { mutableStateOf<HostListOverlay?>(null) }
    val focus = remember { FocusRequester() }
    val scroll = rememberScrollState()

    LaunchedEffect(savedServers == null, sessionItems, serverItems) {
        if (savedServers != null) selection.show(listOf(HostListItem.Add) + sessionItems + serverItems)
    }
    KeepFocus(focus, isWanted = savedServers != null && overlay == null)

    fun connect(server: HostProfile) {
        sessionManager.queueOpen(server)
        onShowTerminal()
    }

    fun open(item: HostListItem) {
        selection.current = item
        when (item) {
            HostListItem.Add -> overlay = HostListOverlay.Pairing
            is HostListItem.Session -> {
                sessionManager.setActive(item.id)
                onShowTerminal()
            }
            is HostListItem.Server -> servers.find { it.id == item.id }?.let(::connect)
        }
    }

    fun showMenu(item: HostListItem, isOpen: Boolean) {
        selection.current = item
        overlay = if (isOpen) HostListOverlay.Menu(item) else null
    }

    fun handleKey(key: Key): Boolean {
        when (key) {
            Key.Escape -> if (sessions.isEmpty()) return false else onShowTerminal()
            Key.DirectionDown -> selection.move(1)
            Key.DirectionUp -> selection.move(-1)
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> selection.current?.let(::open)
            else -> return false
        }
        return true
    }

    HostListDialogs(
        overlay = overlay,
        sessions = sessions,
        viewModel = viewModel,
        sessionManager = sessionManager,
        onOverlay = { overlay = it },
        onConnect = ::connect,
    )
    if (overlay?.isForm == true) return

    Scaffold(
        modifier = Modifier
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                overlay == null && event.type == KeyEventType.KeyDown && handleKey(event.key)
            },
        containerColor = MaterialTheme.colorScheme.surfaceDim,
        topBar = {
            HostListTopBar(
                isAddSelected = selection.current == HostListItem.Add,
                onAdd = { open(HostListItem.Add) },
            )
        },
    ) { padding ->
        when {
            savedServers == null -> Unit

            sessions.isEmpty() && servers.isEmpty() ->
                EmptyServerList(onAdd = { open(HostListItem.Add) }, modifier = Modifier.padding(padding))

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scroll)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (sessions.isNotEmpty()) {
                    RowGroup("Open Sessions", sessionItems, onMove = sessionManager::reorder) { item ->
                        val session = sessions.find { it.id == item.id } ?: return@RowGroup
                        SessionRow(
                            session = session,
                            isSelected = selection.current == item,
                            isMenuOpen = overlay == HostListOverlay.Menu(item),
                            onMenu = { showMenu(item, it) },
                            onOpen = { open(item) },
                            onRename = { overlay = HostListOverlay.Rename(session) },
                            onClose = {
                                overlay = null
                                sessionManager.disconnect(item.id)
                            },
                            modifier = Modifier.longPressDraggableHandle(
                                onDragStarted = { selection.current = item },
                            ),
                        )
                    }
                }
                if (servers.isNotEmpty()) {
                    RowGroup("Servers", serverItems, onMove = viewModel::move) { item ->
                        val server = servers.find { it.id == item.id } ?: return@RowGroup
                        ServerRow(
                            server = server,
                            isSelected = selection.current == item,
                            isMenuOpen = overlay == HostListOverlay.Menu(item),
                            onMenu = { showMenu(item, it) },
                            onOpen = { open(item) },
                            onEdit = { overlay = HostListOverlay.Editor(server) },
                            onDelete = { overlay = HostListOverlay.Delete(server) },
                            modifier = Modifier.longPressDraggableHandle(
                                onDragStarted = { selection.current = item },
                            ),
                        )
                    }
                }
            }
        }
    }
}
