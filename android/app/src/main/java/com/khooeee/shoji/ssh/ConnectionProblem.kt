package com.khooeee.shoji.ssh

import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.GeneralSecurityException
import net.schmizz.sshj.transport.TransportException
import net.schmizz.sshj.userauth.UserAuthException

/**
 * Says why connecting to [host] failed, and what to check, in words that don't need SSH knowledge.
 *
 * [allowedLogins] are the kinds of login the server offered, by their SSH names, if it got that far.
 */
fun describeConnectionProblem(
    error: Exception,
    host: String,
    port: Int,
    login: Login,
    allowedLogins: Collection<String>,
): String {
    val causes = generateSequence<Throwable>(error) { it.cause }.take(10).toList()
    return when {
        causes.any { it is UnknownHostException } ->
            "Can't find $host. Check the address and your network."

        causes.any { it is SocketTimeoutException } ->
            "$host didn't answer. Check the address, and that you're on the right network."

        causes.any { it.message.orEmpty().contains("refused", ignoreCase = true) } ->
            "$host is there, but refused port $port. Check the port, and that SSH is running."

        // A connection that breaks during login also ends up as a login error, with the real one inside.
        error is UserAuthException &&
            causes.none { it is TransportException || it is GeneralSecurityException } ->
            describeRefusedLogin(login, allowedLogins)

        // The innermost error is the original one.
        else -> causes.mapNotNull { it.message }.lastOrNull() ?: error.javaClass.simpleName
    }
}

private fun describeRefusedLogin(login: Login, allowed: Collection<String>): String = when (login) {
    is Login.Password ->
        if (allowed.isEmpty() || "password" in allowed || "keyboard-interactive" in allowed) {
            "The server didn't accept this username and password."
        } else {
            "This server doesn't accept passwords. Edit the server to sign in with a key."
        }

    Login.DeviceKey ->
        if (allowed.isEmpty() || "publickey" in allowed) {
            "The server didn't accept this device's key. Edit the server to copy the public key, add it to " +
                "~/.ssh/authorized_keys on the server, and check the username."
        } else {
            "This server doesn't accept keys. Edit the server to sign in with a password."
        }
}
