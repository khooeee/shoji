import Foundation
import SecureShell

/// What the QR code or pairing sound of a waiting machine carries. `pair/PROTOCOL.md` describes both.
nonisolated struct ScannedInvitation: Sendable {
    private static let alphabet = Array("0123456789ABCDEFGHJKMNPQRSTVWXYZ")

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

    /// Decodes a compact binary payload from a pairing sound, or returns `nil` if malformed.
    init?(soundBytes bytes: [UInt8]) {
        guard bytes.count >= 9 else { return nil }
        let flags = bytes[0]
        guard (flags >> 4) == 1, (flags & 0x0e) == 0 else { return nil }
        let hasCustomPort = (flags & 0x01) != 0

        var bits = 0
        var count = 0
        var codeText = ""
        codeText.reserveCapacity(10)
        for index in 1...7 {
            bits = (bits << 8) | Int(bytes[index])
            count += 8
            while count >= 5, codeText.count < 10 {
                count -= 5
                codeText.append(Self.alphabet[(bits >> count) & 0x1f])
            }
        }
        guard (bits & 0x3f) == 0, let code = PairingCode(typed: codeText) else { return nil }

        var offset = 8
        let port: Int
        if hasCustomPort {
            guard offset + 2 <= bytes.count else { return nil }
            port = (Int(bytes[offset]) << 8) | Int(bytes[offset + 1])
            offset += 2
            guard (1...65535).contains(port) else { return nil }
        } else {
            port = 22
        }

        guard offset < bytes.count else { return nil }
        let userLength = Int(bytes[offset])
        offset += 1
        guard userLength > 0, offset + userLength <= bytes.count,
            let username = String(bytes: bytes[offset..<(offset + userLength)], encoding: .utf8),
            !username.isEmpty, !username.contains(where: \.isWhitespace)
        else { return nil }
        offset += userLength

        var servers: [ServerAddress] = []
        while offset < bytes.count {
            let tag = Int(bytes[offset])
            offset += 1
            let host: String
            if tag == 0 {
                guard offset + 4 <= bytes.count else { return nil }
                host = "\(bytes[offset]).\(bytes[offset + 1]).\(bytes[offset + 2]).\(bytes[offset + 3])"
                offset += 4
            } else {
                guard offset + tag <= bytes.count,
                    let text = String(bytes: bytes[offset..<(offset + tag)], encoding: .utf8),
                    !text.isEmpty, !text.contains(where: \.isWhitespace)
                else { return nil }
                offset += tag
                host = text
            }
            servers.append(ServerAddress(host: host, port: port))
        }

        self.code = code
        self.username = username
        self.port = port
        self.servers = servers
    }

    /// The first server, written the way the machine shows it.
    var bestServer: String? {
        servers.first.map { server in
            let host = server.host.contains(":") && port != 22 ? "[\(server.host)]" : server.host
            return port == 22 ? "\(username)@\(host)" : "\(username)@\(host):\(port)"
        }
    }
}
