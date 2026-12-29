package com.khooeee.shoji.session

import android.os.Handler
import android.os.Looper
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.ssh.SshShell
import com.termux.terminal.TerminalSession
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * App-scoped registry of live SSH sessions. Survives leaving the session screen.
 * Each connect creates a new session — including multiple to the same host.
 */
class SessionManager {
    private val _sessions = MutableStateFlow<List<OpenSession>>(emptyList())
    val sessions: StateFlow<List<OpenSession>> = _sessions.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _pendingOpen = MutableStateFlow<PendingOpen?>(null)
    val pendingOpen: StateFlow<PendingOpen?> = _pendingOpen.asStateFlow()

    /** Session ids quiet for [IDLE_TIMEOUT_MS]. */
    private val _idleIds = MutableStateFlow<Set<String>>(emptySet())
    val idleIds: StateFlow<Set<String>> = _idleIds.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val idleRunnables = mutableMapOf<String, Runnable>()

    fun queueOpen(server: HostProfile) {
        _pendingOpen.value = PendingOpen(server)
    }

    /** Connects a session again that ended with a problem, with what is known about its [server] now. */
    fun queueRetry(session: OpenSession, server: HostProfile) {
        _pendingOpen.value = PendingOpen(server, retry = session)
    }

    fun consumePending(): PendingOpen? {
        val pending = _pendingOpen.value ?: return null
        _pendingOpen.value = null
        return pending
    }

    fun clearPending() {
        _pendingOpen.value = null
    }

    /** Output or input observed — clear idle and restart the quiet timer. */
    fun onTerminalActivity(terminal: TerminalSession) {
        val id = _sessions.value.find { it.terminalSession === terminal }?.id ?: return
        onSessionActivity(id)
    }

    fun onSessionActivity(id: String) {
        if (_sessions.value.none { it.id == id }) return
        if (id in _idleIds.value) {
            _idleIds.update { it - id }
        }
        idleRunnables.remove(id)?.let { mainHandler.removeCallbacks(it) }
        val markIdle = Runnable {
            if (_sessions.value.any { it.id == id }) {
                _idleIds.update { it + id }
            }
            idleRunnables.remove(id)
        }
        idleRunnables[id] = markIdle
        mainHandler.postDelayed(markIdle, IDLE_TIMEOUT_MS)
    }

    fun rename(id: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        val current = _sessions.value.find { it.id == id } ?: return
        if (current.title.equals(trimmed, ignoreCase = true)) {
            if (current.title != trimmed) {
                _sessions.update { list ->
                    list.map { session ->
                        if (session.id == id) session.copy(title = trimmed) else session
                    }
                }
            }
            return
        }
        val taken = _sessions.value.any { session ->
            session.id != id && session.title.equals(trimmed, ignoreCase = true)
        }
        if (taken) return
        _sessions.update { list ->
            list.map { session ->
                if (session.id == id) session.copy(title = trimmed) else session
            }
        }
    }

    fun activeSession(): OpenSession? =
        _sessions.value.find { it.id == _activeId.value }

    fun setActive(id: String) {
        if (_sessions.value.any { it.id == id }) {
            _activeId.value = id
        }
    }

    /** Cycle the active session. No-op with fewer than two sessions; still safe to call. */
    fun selectAdjacent(forward: Boolean) {
        val list = _sessions.value
        if (list.size < 2) return
        val idx = list.indexOfFirst { it.id == _activeId.value }
        if (idx < 0) return
        val next = if (forward) {
            (idx + 1) % list.size
        } else {
            (idx - 1 + list.size) % list.size
        }
        _activeId.value = list[next].id
    }

    /** Reorder open sessions (tab strip). Active selection follows by id. */
    fun reorder(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        _sessions.update { list ->
            if (fromIndex !in list.indices || toIndex !in list.indices) return@update list
            list.toMutableList().apply {
                add(toIndex, removeAt(fromIndex))
            }
        }
    }

    fun register(
        pending: PendingOpen,
        shell: SshShell,
        terminalSession: TerminalSession,
    ): OpenSession {
        val open = OpenSession(
            id = UUID.randomUUID().toString(),
            server = pending.server,
            title = uniqueTitle(pending.server.title),
            shell = shell,
            terminalSession = terminalSession,
        )
        _sessions.update { it + open }
        _activeId.value = open.id
        onSessionActivity(open.id)
        return open
    }

    /** A session connects to [server] again, which may have changed since the session opened. */
    fun update(id: String, server: HostProfile) {
        _sessions.update { list -> list.map { if (it.id == id) it.copy(server = server) else it } }
        onSessionActivity(id)
    }

    fun disconnect(id: String) {
        val open = _sessions.value.find { it.id == id } ?: return
        val terminal = open.terminalSession
        if (terminal != null && terminal.isRunning) {
            terminal.finishIfRunning()
        } else {
            remove(id)
        }
    }

    fun disconnectActive() {
        val id = _activeId.value ?: return
        disconnect(id)
    }

    /** The shell has ended, or the user closed it. After a problem, a session stays until the user decides. */
    fun onTerminalFinished(terminal: TerminalSession) {
        _sessions.value.find { it.terminalSession === terminal }?.let { remove(it.id) }
    }

    fun onTitleChanged(terminal: TerminalSession) {
        val open = _sessions.value.find { it.terminalSession === terminal } ?: return
        open.shellTitle.value = terminal.title.orEmpty().trim()
    }

    fun sessionCountForHost(hostProfileId: String): Int =
        _sessions.value.count { it.server.id == hostProfileId }

    private fun uniqueTitle(base: String): String {
        val root = base.trim().ifEmpty { "Session" }
        if (_sessions.value.none { it.title.equals(root, ignoreCase = true) }) {
            return root
        }
        var n = 2
        while (true) {
            val candidate = "$root $n"
            if (_sessions.value.none { it.title.equals(candidate, ignoreCase = true) }) {
                return candidate
            }
            n++
        }
    }

    private fun remove(id: String) {
        val list = _sessions.value
        val index = list.indexOfFirst { it.id == id }
        val wasActive = _activeId.value == id
        idleRunnables.remove(id)?.let { mainHandler.removeCallbacks(it) }
        _idleIds.update { it - id }
        _sessions.update { sessions -> sessions.filterNot { it.id == id } }
        if (!wasActive || index < 0) return
        val remaining = _sessions.value
        if (remaining.isEmpty()) {
            _activeId.value = null
            return
        }
        // Prefer the tab that shifted into this index (former next); if we closed the last, take previous.
        _activeId.value = remaining.getOrNull(index)?.id ?: remaining.last().id
    }

    companion object {
        private const val IDLE_TIMEOUT_MS = 60_000L
    }
}
