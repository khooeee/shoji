package com.khooeee.shoji.ssh

import java.net.SocketTimeoutException
import java.net.UnknownHostException
import net.schmizz.sshj.transport.TransportException
import net.schmizz.sshj.userauth.UserAuthException

/** Says why connecting to [host] failed, and what to check, in words that don't need SSH knowledge. */
fun describeConnectionProblem(error: Exception, host: String, port: Int): String {
    val causes = generateSequence<Throwable>(error) { it.cause }.take(10).toList()
    return when {
        causes.any { it is UnknownHostException } ->
            "Can't find $host. Check the address and your network."

        causes.any { it is SocketTimeoutException } ->
            "$host didn't answer. Check the address, and that you're on the right network."

        causes.any { it.message.orEmpty().contains("refused", ignoreCase = true) } ->
            "$host is there, but refused port $port. Check the port, and that SSH is running."

        // A connection that breaks during login also ends up as a login error, with the real one inside.
        error is UserAuthException && causes.none { it is TransportException } ->
            "The server didn't accept this username and password. It may also only allow SSH keys, " +
                "which Shoji doesn't support yet."

        // The innermost error is the original one.
        else -> causes.mapNotNull { it.message }.lastOrNull() ?: error.javaClass.simpleName
    }
}
