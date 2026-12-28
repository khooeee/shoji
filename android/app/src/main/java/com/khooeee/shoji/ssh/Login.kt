package com.khooeee.shoji.ssh

/** How to prove to the server who is connecting. */
sealed interface Login {
    class Password(val password: String) : Login

    /** The key kept in this device's Keystore. See [com.khooeee.shoji.ssh.DeviceKey]. */
    data object DeviceKey : Login
}
