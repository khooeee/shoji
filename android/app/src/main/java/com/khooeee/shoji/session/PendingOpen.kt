package com.khooeee.shoji.session

import com.khooeee.shoji.data.HostProfile

/** A session to open on [server] once there is a password or key, or an earlier one to [retry]. */
data class PendingOpen(val server: HostProfile, val retry: OpenSession? = null)
