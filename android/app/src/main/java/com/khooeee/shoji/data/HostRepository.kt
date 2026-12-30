package com.khooeee.shoji.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.hostDataStore: DataStore<Preferences> by preferencesDataStore(name = "hosts")

class HostRepository(context: Context) {
    private val appContext = context.applicationContext
    private val hostsKey = stringPreferencesKey("hosts_json")
    private val vault = PasswordVault(appContext)

    val hosts: Flow<List<HostProfile>> = appContext.hostDataStore.data.map { prefs ->
        decode(prefs[hostsKey].orEmpty())
    }

    /** Without a [password], the saved one stays, unless the host now signs in with the key. */
    suspend fun upsert(profile: HostProfile, password: String?) {
        withContext(Dispatchers.IO) {
            if (password != null) {
                vault.set(profile.id, password)
            }
            appContext.hostDataStore.edit { prefs ->
                val current = decode(prefs[hostsKey].orEmpty()).toMutableList()
                val index = current.indexOfFirst { it.id == profile.id }
                if (index >= 0) {
                    current[index] = profile
                } else {
                    current.add(0, profile)
                }
                prefs[hostsKey] = encode(current)
            }
            forgetUnusedPasswords()
        }
    }

    /** A host that signs in with the key has no use for the password it had before. */
    suspend fun forgetUnusedPasswords() {
        withContext(Dispatchers.IO) {
            hosts.first().filter { it.signIn == SignIn.Key }.forEach { vault.delete(it.id) }
        }
    }

    suspend fun delete(id: String) {
        withContext(Dispatchers.IO) {
            vault.delete(id)
            appContext.hostDataStore.edit { prefs ->
                val current = decode(prefs[hostsKey].orEmpty()).filterNot { it.id == id }
                prefs[hostsKey] = encode(current)
            }
        }
    }

    fun hasPassword(hostId: String): Boolean = vault.has(hostId)

    suspend fun getPassword(hostId: String): String? = withContext(Dispatchers.IO) {
        vault.get(hostId)
    }

    /** Gives the host at [from] the place of the one at [to]. */
    suspend fun move(from: Int, to: Int) {
        withContext(Dispatchers.IO) {
            appContext.hostDataStore.edit { prefs ->
                val current = decode(prefs[hostsKey].orEmpty()).toMutableList()
                if (from !in current.indices || to !in current.indices) return@edit
                current.add(to, current.removeAt(from))
                prefs[hostsKey] = encode(current)
            }
        }
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString()

        private fun encode(hosts: List<HostProfile>): String {
            val array = JSONArray()
            hosts.forEach { host ->
                array.put(
                    JSONObject()
                        .put("id", host.id)
                        .put("name", host.name)
                        .put("host", host.host)
                        .put("port", host.port)
                        .put("username", host.username)
                        .put("signIn", host.signIn.name)
                        .put("startupCommand", host.startupCommand.orEmpty()),
                )
            }
            return array.toString()
        }

        private fun decode(raw: String): List<HostProfile> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            HostProfile(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                host = obj.getString("host"),
                                port = obj.optInt("port", 22),
                                username = obj.getString("username"),
                                signIn = SignIn.entries.find { it.name == obj.optString("signIn") } ?: SignIn.Password,
                                startupCommand = readStartupCommand(obj),
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        /**
         * Prefer [startupCommand]. Legacy [startupDirectory] becomes `cd <path>` with the
         * same quoting rules the old inject used.
         */
        private fun readStartupCommand(obj: JSONObject): String? {
            if (obj.has("startupCommand")) {
                return obj.optString("startupCommand", "").trim().ifEmpty { null }
            }
            val dir = obj.optString("startupDirectory", "").trim()
            if (dir.isEmpty()) return null
            return "cd ${formatCdTarget(dir)}"
        }

        private fun formatCdTarget(path: String): String {
            if (path == "~") return "~"
            if (path.startsWith("~/")) {
                return "~/" + shellDoubleQuote(path.removePrefix("~/"))
            }
            return shellDoubleQuote(path)
        }

        private fun shellDoubleQuote(value: String): String = buildString(value.length + 2) {
            append('"')
            for (c in value) {
                when (c) {
                    '\\', '"', '`' -> {
                        append('\\')
                        append(c)
                    }
                    else -> append(c)
                }
            }
            append('"')
        }
    }
}
