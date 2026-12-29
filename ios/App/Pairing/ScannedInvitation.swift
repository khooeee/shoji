import Foundation
import SecureShell

/// What the QR code of a waiting machine says. `pair/PROTOCOL.md` describes it.
struct ScannedInvitation {
    let code: PairingCode
    let username: String
    let port: Int
    /// Where the machine may be reached, best first. Empty if it doesn't know.
    let servers: [ServerAddress]

    /// Returns `nil` for any other QR code.
    init?(_ text: String) {
        let parts = text.split(separator: "/", omittingEmptySubsequences: false)
            .map { $0.removingPercentEncoding ?? "" }
        guard parts.count >= 4, parts[0] == "shoji-pair:1", let code = PairingCode(typed: parts[1]),
            let port = Int(parts[3]), (1...65535).contains(port), !parts[2...].contains("")
        else { return nil }
        self.code = code
        self.username = parts[2]
        self.port = port
        servers = parts[4...].map { ServerAddress(host: $0, port: port) }
    }

    /// The first server, written the way the machine shows it.
    var bestServer: String? {
        servers.first.map { port == 22 ? "\(username)@\($0.host)" : "\(username)@\($0)" }
    }
}
