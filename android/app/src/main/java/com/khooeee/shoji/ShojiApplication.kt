package com.khooeee.shoji

import android.app.Application
import com.khooeee.shoji.session.SessionManager
import com.khooeee.shoji.ssh.CryptoInit

class ShojiApplication : Application() {
    lateinit var sessionManager: SessionManager
        private set

    override fun onCreate() {
        super.onCreate()
        CryptoInit.ensureBouncyCastle()
        sessionManager = SessionManager()
    }
}
