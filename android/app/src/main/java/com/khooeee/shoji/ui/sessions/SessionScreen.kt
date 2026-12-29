package com.khooeee.shoji.ui.sessions

import android.view.KeyEvent.KEYCODE_ENTER
import android.view.KeyEvent.KEYCODE_F
import android.view.KeyEvent.KEYCODE_N
import android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
import android.view.KeyEvent.KEYCODE_R
import android.view.KeyEvent.KEYCODE_TAB
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khooeee.shoji.data.SignIn
import com.khooeee.shoji.session.OpenSession
import com.khooeee.shoji.session.PendingOpen
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ssh.Login
import com.khooeee.shoji.ssh.ServerTrust
import com.khooeee.shoji.ssh.ShellState
import com.khooeee.shoji.terminal.ExtraKeysState
import com.khooeee.shoji.terminal.rememberSoftKeyboardVisible
import com.khooeee.shoji.ui.HostListViewModel
import com.khooeee.shoji.ui.components.ExtraKeysBar
import com.khooeee.shoji.ui.components.RenameSessionDialog
import com.khooeee.shoji.ui.theme.LocalTerminalTheme
import com.termux.view.TerminalView

private val enterKeys = setOf(KEYCODE_ENTER, KEYCODE_NUMPAD_ENTER)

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
    // Keyed, so that a session never shows with the state of the one before it.
    val state = active?.let { key(it.id) { it.shell.state.collectAsStateWithLifecycle().value } }
    val problem = state as? ShellState.Failed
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
        // A first connection that failed leaves nothing to come back to.
        if (problem != null && !active.shell.hasOpened) sessionManager.disconnect(active.id)
        sessionManager.clearPending()
        awaitingPasswordFor = null
        isStarting = false
        leaveToHosts()
    }

    fun retry() {
        val session = active ?: return
        // The user may have edited the server to fix what went wrong.
        val server = servers?.find { it.id == session.server.id } ?: session.server
        sessionManager.queueRetry(session, server)
    }

    fun closeFind() {
        find.close()
        terminalView?.requestFocus()
    }

    /** Returns false for keys that are for the shell. */
    fun handleKey(keyCode: Int, isCtrl: Boolean, isShift: Boolean): Boolean {
        when {
            isCtrl && keyCode == KEYCODE_TAB -> sessionManager.selectAdjacent(forward = !isShift)
            isCtrl && isShift && keyCode == KEYCODE_N -> leave()
            isCtrl && isShift && keyCode == KEYCODE_R -> renaming = sessionManager.activeSession()
            isCtrl && isShift && keyCode == KEYCODE_F -> find.open()
            problem != null && !find.isOpen && keyCode in enterKeys -> retry()
            else -> return false
        }
        return true
    }

    BackHandler { if (find.isOpen) closeFind() else leave() }

    // Makes room for the reason.
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(problem) { if (problem != null) keyboard?.hide() }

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
                val login = when (pending.server.signIn) {
                    SignIn.Key -> Login.DeviceKey
                    SignIn.Password ->
                        viewModel.passwordFor(pending.server.id)?.takeIf { it.isNotEmpty() }?.let(Login::Password)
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
        sessions.forEach { session -> applyTerminalScheme(session.terminalSession, terminalTheme) }
    }

    Scaffold(
        modifier = Modifier.onPreviewKeyEvent { event ->
            event.type == KeyEventType.KeyDown &&
                handleKey(event.key.nativeKeyCode, event.isCtrlPressed, event.isShiftPressed)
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
            if (active == null || state == null) return@Column
            Box(modifier = Modifier.weight(1f)) {
                key(active.id) {
                    TerminalPane(
                        terminal = active.terminalSession,
                        sessionManager = sessionManager,
                        extraKeys = extraKeys,
                        canTakeFocus = renaming == null && !find.isOpen,
                        onKey = ::handleKey,
                        onOutput = find::outputChanged,
                        onView = { terminalView = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    )
                }
                ConnectionStatus(
                    state = state,
                    serverName = active.server.title,
                    onRetry = ::retry,
                    onClose = { sessionManager.disconnect(active.id) },
                )
            }
            if (showExtraKeys) ExtraKeysBar(state = extraKeys, terminalView = terminalView)
        }
    }

    awaitingPasswordFor?.let { pending ->
        PasswordDialog(
            server = pending.server,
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
