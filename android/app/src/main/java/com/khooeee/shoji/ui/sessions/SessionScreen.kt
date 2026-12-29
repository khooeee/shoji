package com.khooeee.shoji.ui.sessions

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khooeee.shoji.data.SignIn
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.session.PendingOpen
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ssh.Login
import com.khooeee.shoji.ssh.ServerTrust
import com.khooeee.shoji.terminal.ExtraKeysState
import com.khooeee.shoji.terminal.rememberSoftKeyboardVisible
import com.khooeee.shoji.ui.HostListViewModel
import com.khooeee.shoji.ui.components.ExtraKeysBar
import com.khooeee.shoji.ui.components.RenameSessionDialog
import com.khooeee.shoji.ui.theme.LocalTerminalTheme
import com.termux.view.TerminalView

/** The terminal of the active session, with the ways to get to the other ones. */
@Composable
fun SessionScreen(
    sessionManager: SessionManager,
    serverTrust: ServerTrust,
    viewModel: HostListViewModel,
    onLeaveToHosts: () -> Unit,
) {
    val sessions by sessionManager.sessions.collectAsStateWithLifecycle()
    val activeId by sessionManager.activeId.collectAsStateWithLifecycle()
    val idleIds by sessionManager.idleIds.collectAsStateWithLifecycle()
    val pendingOpen by sessionManager.pendingOpen.collectAsStateWithLifecycle()
    val servers by viewModel.hosts.collectAsStateWithLifecycle()
    val active = sessions.find { it.id == activeId }
    val terminalTheme = LocalTerminalTheme.current
    val latestTheme by rememberUpdatedState(terminalTheme)
    val leaveToHosts by rememberUpdatedState(onLeaveToHosts)

    var awaitingPasswordFor by remember { mutableStateOf<PendingOpen?>(null) }
    var isStarting by remember { mutableStateOf(false) }
    var hadLiveSession by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<OpenSession?>(null) }
    var terminalView by remember { mutableStateOf<TerminalView?>(null) }
    val find = remember { FindState() }
    val extraKeys = remember { ExtraKeysState() }
    val showExtraKeys = rememberSoftKeyboardVisible()

    fun leave() {
        sessionManager.clearPending()
        awaitingPasswordFor = null
        isStarting = false
        leaveToHosts()
    }

    fun closeFind() {
        find.close()
        terminalView?.requestFocus()
    }

    /** What Ctrl with another key does. Returns false for keys that are for the shell. */
    fun handleShortcut(keyCode: Int, isShift: Boolean): Boolean {
        when {
            keyCode == KeyEvent.KEYCODE_TAB -> sessionManager.selectAdjacent(forward = !isShift)
            !isShift -> return false
            keyCode == KeyEvent.KEYCODE_N -> leave()
            keyCode == KeyEvent.KEYCODE_R -> renaming = sessionManager.activeSession()
            keyCode == KeyEvent.KEYCODE_F -> find.open()
            else -> return false
        }
        return true
    }

    BackHandler { if (find.isOpen) closeFind() else leave() }

    LaunchedEffect(showExtraKeys) { if (!showExtraKeys) extraKeys.consumeOneShot() }

    LaunchedEffect(find.isOpen, find.query.text, find.revision, activeId, terminalView) {
        find.search(active?.terminalSession)
    }
    LaunchedEffect(find.matches, find.index, terminalView) {
        val match = find.match
        if (match == null) {
            terminalView?.clearSearchResult()
        } else {
            terminalView?.showSearchResult(match.startColumn, match.row, match.endColumn)
        }
    }

    LaunchedEffect(sessions.isEmpty(), pendingOpen, awaitingPasswordFor, isStarting) {
        if (sessions.isNotEmpty()) hadLiveSession = true
        val isOpening = pendingOpen != null || awaitingPasswordFor != null || isStarting
        if (hadLiveSession && sessions.isEmpty() && !isOpening) leaveToHosts()
    }

    // Collected here, because an effect keyed on what is pending would be cancelled by consuming it.
    LaunchedEffect(Unit) {
        sessionManager.pendingOpen.collect { pending ->
            if (pending == null) return@collect
            sessionManager.consumePending()
            isStarting = true
            try {
                val login = when (pending.signIn) {
                    SignIn.Key -> Login.DeviceKey
                    SignIn.Password ->
                        viewModel.passwordFor(pending.hostProfileId)?.takeIf { it.isNotEmpty() }?.let(Login::Password)
                }
                if (login == null) {
                    awaitingPasswordFor = pending
                } else {
                    startSession(sessionManager, serverTrust, pending, login, latestTheme)
                }
            } finally {
                isStarting = false
            }
        }
    }

    LaunchedEffect(terminalTheme, sessions) {
        sessions.forEach { session -> session.terminalSession?.let { applyTerminalScheme(it, terminalTheme) } }
    }

    Scaffold(
        modifier = Modifier.onPreviewKeyEvent { event ->
            event.type == KeyEventType.KeyDown && event.isCtrlPressed &&
                handleShortcut(event.key.nativeKeyCode, event.isShiftPressed)
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                SessionHeader(session = active, onBack = ::leave, onFind = find::open) { close ->
                    if (active == null) return@SessionHeader
                    SessionMenu(
                        current = active,
                        sessions = sessions,
                        servers = servers.orEmpty(),
                        onShow = { close(); sessionManager.setActive(it.id) },
                        onOpen = { close(); sessionManager.queueOpen(it) },
                        onRename = { close(); renaming = active },
                        onClose = { close(); sessionManager.disconnect(active.id) },
                    )
                }
                if (find.isOpen && active != null) FindBar(find, onClose = ::closeFind)
                if (sessions.size > 1) {
                    SessionTabs(sessions, activeId, idleIds, sessionManager, onRename = { renaming = it })
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
            val terminal = active?.terminalSession
            if (terminal == null) {
                Text(
                    if (awaitingPasswordFor != null) "Enter password to connect" else "Connecting…",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(24.dp),
                )
                return@Column
            }
            key(activeId) {
                TerminalPane(
                    terminal = terminal,
                    sessionManager = sessionManager,
                    extraKeys = extraKeys,
                    canTakeFocus = renaming == null && !find.isOpen,
                    onShortcut = ::handleShortcut,
                    onOutput = find::outputChanged,
                    onView = { terminalView = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
            }
            if (showExtraKeys) ExtraKeysBar(state = extraKeys, terminalView = terminalView)
        }
    }

    awaitingPasswordFor?.let { pending ->
        PasswordDialog(
            username = pending.username,
            host = pending.host,
            onDismiss = {
                awaitingPasswordFor = null
                if (sessions.isEmpty()) leaveToHosts()
            },
            onConnect = { password ->
                awaitingPasswordFor = null
                startSession(sessionManager, serverTrust, pending, Login.Password(password), latestTheme)
            },
        )
    }

    renaming?.let { session ->
        RenameSessionDialog(
            session = session,
            sessions = sessions,
            onDismiss = { renaming = null },
            onRename = { name ->
                sessionManager.rename(session.id, name)
                renaming = null
            },
        )
    }
}
