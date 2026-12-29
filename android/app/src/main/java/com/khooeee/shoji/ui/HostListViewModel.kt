package com.khooeee.shoji.ui

import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.khooeee.shoji.ShojiApplication
import com.khooeee.shoji.data.HostProfile
import com.khooeee.shoji.data.HostRepository
import com.khooeee.shoji.data.SignIn
import com.khooeee.shoji.pairing.Pairing
import com.khooeee.shoji.pairing.PairingCode
import com.khooeee.shoji.ssh.DeviceKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Survives leaving the host list so selection can be restored on return. */
sealed interface RememberedHostSelection {
    data object Fab : RememberedHostSelection
    data class Host(val id: String) : RememberedHostSelection
}

class HostListViewModel(private val app: ShojiApplication) : AndroidViewModel(app) {
    private val repository = HostRepository(app)

    /** Null until DataStore emits; empty list means no saved hosts. */
    val hosts: StateFlow<List<HostProfile>?> = repository.hosts
        .map<List<HostProfile>, List<HostProfile>?> { it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    var rememberedSelection: RememberedHostSelection? = null
        private set

    fun rememberSelection(selection: RememberedHostSelection) {
        rememberedSelection = selection
    }

    fun save(profile: HostProfile, password: String?) {
        viewModelScope.launch {
            repository.upsert(profile, password)
        }
    }

    /**
     * Pairs with a machine, then trusts and saves it. Pairing again with a server that is already on
     * the list only changes how to sign in to it.
     */
    suspend fun pair(pairing: Pairing, code: PairingCode): HostProfile {
        val deviceKey = withContext(Dispatchers.IO) { DeviceKey.loadOrCreate() }
        pairing.finish(code, deviceKey.public, deviceName())
        app.serverTrust.remember(pairing.identity)

        val server = pairing.server
        val saved = repository.hosts.first()
        val known = saved.find {
            it.host.equals(server.host, ignoreCase = true) && it.port == server.port && it.username == server.username
        }
        val profile = known?.copy(signIn = SignIn.Key) ?: HostProfile(
            id = HostRepository.newId(),
            name = unusedName(server.host.removeSuffix(".local"), saved),
            host = server.host,
            port = server.port,
            username = server.username,
            signIn = SignIn.Key,
        )
        repository.upsert(profile, password = null)
        return profile
    }

    private fun unusedName(name: String, saved: List<HostProfile>): String =
        (sequenceOf(name) + generateSequence(2) { it + 1 }.map { "$name $it" })
            .first { candidate -> saved.none { it.name.equals(candidate, ignoreCase = true) } }

    /** What the machine calls this device in its list of keys, such as `daylight-dc-1`. */
    private fun deviceName(): String = "${Build.MANUFACTURER} ${Build.MODEL}".lowercase()
        .split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.distinct().joinToString("-").ifEmpty { "android" }

    fun delete(id: String) {
        viewModelScope.launch {
            repository.delete(id)
        }
        val remembered = rememberedSelection
        if (remembered is RememberedHostSelection.Host && remembered.id == id) {
            rememberedSelection = null
        }
    }

    fun reorder(ordered: List<HostProfile>) {
        viewModelScope.launch {
            repository.reorder(ordered)
        }
    }

    suspend fun passwordFor(hostId: String): String? = repository.getPassword(hostId)
}
