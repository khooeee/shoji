package com.khooeee.shoji.data

import android.content.Context
import com.khooeee.shoji.ssh.ServerIdentity

/** Identities of the servers the user has trusted, one per address. */
class KnownServers(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun find(address: String): ServerIdentity? {
        val (algorithm, publicKey) = prefs.getString(address, null)
            ?.split(' ')
            ?.takeIf { it.size == 2 }
            ?: return null
        return ServerIdentity(address, algorithm, publicKey)
    }

    fun remember(identity: ServerIdentity) {
        prefs.edit().putString(identity.address, "${identity.algorithm} ${identity.publicKey}").apply()
    }

    companion object {
        private const val PREFS_NAME = "shoji_known_servers"
    }
}
