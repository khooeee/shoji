import Foundation
import SecureShell

/// A server written the way the machine shows it: `you@laptop.local`, with a port unless it is the usual one.
struct TypedServer {
    let username: String
    let server: ServerAddress

    /// Returns `nil` while something is missing.
    init?(_ typed: String, defaultPort: Int = ServerAddress.defaultPort) {
        let text = typed.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let at = text.lastIndex(of: "@"), !text.contains(where: \.isWhitespace) else { return nil }
        username = String(text[..<at])

        var host = text[text.index(after: at)...]
        var port = defaultPort
        // Colons inside an IPv6 address don't start a port, unless brackets show where it ends.
        let hasPort = host.hasPrefix("[") ? host.contains("]:") : host.count { $0 == ":" } == 1
        if hasPort, let colon = host.lastIndex(of: ":") {
            port = Int(host[host.index(after: colon)...]) ?? 0
            host = host[..<colon]
        }
        if host.hasPrefix("["), host.hasSuffix("]") { host = host.dropFirst().dropLast() }
        guard !username.isEmpty, !host.isEmpty, ServerAddress.validPorts.contains(port) else { return nil }
        server = ServerAddress(host: String(host), port: port)
    }
}
