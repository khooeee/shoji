package com.khooeee.shoji.ssh

import com.khooeee.shoji.data.KnownServers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Decides which servers to trust, asking the user about new and changed ones. App-scoped. */
class ServerTrust(private val knownServers: KnownServers) {

    /** A server waiting for the user's answer. [saved] is set when it used to have another identity. */
    class Question(val shown: ServerIdentity, val saved: ServerIdentity?) {
        internal val answer = CompletableDeferred<Boolean>()

        fun reply(trust: Boolean) {
            answer.complete(trust)
        }
    }

    private val _question = MutableStateFlow<Question?>(null)
    val question: StateFlow<Question?> = _question.asStateFlow()

    private val oneAtATime = Mutex()

    fun savedIdentity(address: String): ServerIdentity? = knownServers.find(address)

    /** Trusts a server without asking, because it has proved in another way which one it is. */
    fun remember(identity: ServerIdentity) = knownServers.remember(identity)

    /** Suspends until the user answers. Remembers the server if they trust it. */
    suspend fun ask(shown: ServerIdentity): Boolean = oneAtATime.withLock {
        val saved = knownServers.find(shown.address)
        // Another tab may have asked about the same server while this one waited.
        if (saved == shown) return@withLock true

        val question = Question(shown, saved)
        _question.value = question
        val trusted = try {
            question.answer.await()
        } finally {
            _question.value = null
        }
        if (trusted) knownServers.remember(shown)
        trusted
    }
}
