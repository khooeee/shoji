package com.khooeee.shoji.pairing

/** A server written the way the machine shows it: `you@laptop.local`, with a port unless it is 22. */
data class TypedServer(val username: String, val host: String, val port: Int) {
    companion object {
        /** Returns null while something is missing. */
        fun read(typed: String, defaultPort: Int = 22): TypedServer? {
            val text = typed.trim()
            val username = text.substringBeforeLast('@', "")
            val address = text.substringAfterLast('@')
            // Colons inside an IPv6 address don't start a port, unless brackets show where it ends.
            val hasPort = if (address.startsWith('[')) "]:" in address else address.count { it == ':' } == 1
            val host = (if (hasPort) address.substringBeforeLast(':') else address).removeSurrounding("[", "]")
            val port = if (hasPort) address.substringAfterLast(':').toIntOrNull() ?: 0 else defaultPort

            val isComplete = username.isNotEmpty() && host.isNotEmpty() && port in 1..65535
            if (!isComplete || text.any(Char::isWhitespace)) return null
            return TypedServer(username, host, port)
        }
    }
}
