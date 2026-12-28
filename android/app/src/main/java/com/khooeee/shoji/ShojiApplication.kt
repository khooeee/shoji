package com.khooeee.shoji

import android.app.Application
import com.khooeee.shoji.data.KnownServers
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ssh.CryptoInit
import com.khooeee.shoji.ssh.ServerTrust

class ShojiApplication : Application() {
    lateinit var sessionManager: SessionManager
        private set
    lateinit var serverTrust: ServerTrust
        private set

    override fun onCreate() {
        super.onCreate()
        CryptoInit.ensureBouncyCastle()
        sessionManager = SessionManager()
        serverTrust = ServerTrust(KnownServers(this))
    }
}
