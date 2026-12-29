package com.khooeee.shoji.ssh

import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalTransport
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session.Shell

/**
 * A login and shell on one server, shown in one [TerminalSession]. After a problem it stays around, so
 * that it can connect again below the earlier output.
 *
 * sshj blocks, so everything runs on [Dispatchers.IO]. Typing and resizing can happen at any time,
 * including while the user decides whether to trust the server, and are passed on once the shell is up.
 */
class SshShell(
    private val firstTarget: ShellTarget,
    private val trust: ServerTrust,
) : TerminalTransport {

    private class WindowSize(val columns: Int, val rows: Int, val widthPx: Int, val heightPx: Int)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val typed = Channel<ByteArray>(Channel.UNLIMITED)
    private val windowSize = MutableStateFlow<WindowSize?>(null)

    @Volatile
    private var terminal: TerminalSession? = null

    @Volatile
    private var client: SSHClient? = null

    /** Whether there has been a shell, so there is something to come back to. */
    @Volatile
    var hasOpened = false
        private set

    private val _state = MutableStateFlow<ShellState>(ShellState.Connecting)
    val state: StateFlow<ShellState> = _state.asStateFlow()

    override fun start(session: TerminalSession, columns: Int, rows: Int, cellWidthPixels: Int, cellHeightPixels: Int) {
        terminal = session
        updateSize(columns, rows, cellWidthPixels, cellHeightPixels)
        connect(session, firstTarget)
    }

    /** Connects again after a problem. The user may have changed the server's settings meanwhile. */
    fun retry(target: ShellTarget) {
        val session = terminal ?: return
        if (state.value !is ShellState.Failed) return
        // What was typed as the connection broke was meant for the old shell.
        while (typed.tryReceive().isSuccess) Unit
        connect(session, target)
    }

    private fun connect(session: TerminalSession, target: ShellTarget) {
        _state.value = ShellState.Connecting
        scope.launch {
            try {
                run(session, target)
            } catch (e: Exception) {
                // Closing the tab breaks the connection too, but that isn't a problem to report.
                ensureActive()
                val broken = client
                val allowedLogins = broken?.userAuth?.allowedMethods.orEmpty()
                val why = describeConnectionProblem(e, target.host, target.port, target.login, allowedLogins)
                val wasOpen = state.value == ShellState.Connected
                _state.value = ShellState.Failed(if (wasOpen) "Connection lost: $why" else why)
                broken?.disconnectQuietly()
                return@launch
            }
            close()
        }
    }

    override fun write(data: ByteArray, offset: Int, count: Int) {
        if (state.value is ShellState.Failed) return
        typed.trySend(data.copyOfRange(offset, offset + count))
    }

    override fun updateSize(columns: Int, rows: Int, cellWidthPixels: Int, cellHeightPixels: Int) {
        windowSize.value = WindowSize(columns, rows, columns * cellWidthPixels, rows * cellHeightPixels)
    }

    override fun close() {
        // Report first: the tab should close now, even if the network is stuck. Repeats are ignored.
        terminal?.onTransportFinished(0)
        scope.cancel()
        typed.close()
        // Saying goodbye uses the network, which Android forbids on the main thread.
        val open = client ?: return
        CoroutineScope(Dispatchers.IO).launch { open.disconnectQuietly() }
    }

    private suspend fun run(session: TerminalSession, target: ShellTarget) {
        val ssh = reach(target) ?: return
        ssh.logIn(target)
        // Started here because sshj would otherwise send the first one in the middle of the handshake.
        ssh.connection.keepAlive.apply {
            keepAliveInterval = KEEP_ALIVE_SECONDS
            start()
        }

        val size = windowSize.filterNotNull().first()
        val shell = ssh.startSession().run {
            allocatePTY("xterm-256color", size.columns, size.rows, size.widthPx, size.heightPx, emptyMap())
            startShell()
        }
        if (hasOpened) TerminalModes.RESET.toByteArray().let { session.processToEmulator(it, it.size) }
        hasOpened = true
        _state.value = ShellState.Connected
        coroutineScope {
            launch { sendTyping(shell.outputStream, target.openingInput) }
            launch { sendResizes(shell, from = size) }
            showOutput(shell, session)
            coroutineContext.cancelChildren()
        }
    }

    /** Connects to a server the user trusts, or returns null if they don't trust it. This doesn't log in. */
    private suspend fun reach(target: ShellTarget): SSHClient? {
        val address = ServerIdentity.address(target.host, target.port)
        while (true) {
            val check = ServerKeyCheck(address, trust.savedIdentity(address))
            val attempt = SSHClient().apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                addHostKeyVerifier(check)
            }
            client = attempt
            try {
                attempt.connect(target.host, target.port)
                // close() may have run before there was a connection for it to end.
                currentCoroutineContext().ensureActive()
                return attempt
            } catch (e: Exception) {
                attempt.disconnectQuietly()
                val refused = check.refused ?: throw e
                if (!trust.ask(refused)) return null
            }
        }
    }

    private fun SSHClient.logIn(target: ShellTarget) = when (val login = target.login) {
        is Login.Password -> authPassword(target.username, login.password)
        Login.DeviceKey -> auth(target.username, StoredKeyLogin(DeviceKey.loadOrCreate()))
    }

    private suspend fun sendTyping(toServer: OutputStream, openingInput: String) {
        toServer.write(openingInput.toByteArray())
        toServer.flush()
        for (bytes in typed) {
            toServer.write(bytes)
            toServer.flush()
        }
    }

    private suspend fun sendResizes(shell: Shell, from: WindowSize) {
        var current = from
        windowSize.filterNotNull().collect { size ->
            if (size === current) return@collect
            current = size
            shell.changeWindowDimensions(size.columns, size.rows, size.widthPx, size.heightPx)
        }
    }

    private fun showOutput(shell: Shell, session: TerminalSession) {
        val chunk = ByteArray(16 * 1024)
        generateSequence { shell.inputStream.read(chunk).takeIf { it >= 0 } }
            .forEach { length -> session.processToEmulator(chunk, length) }
    }

    private fun SSHClient.disconnectQuietly() {
        runCatching { disconnect() }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val KEEP_ALIVE_SECONDS = 30
    }
}
