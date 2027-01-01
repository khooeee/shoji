import CryptoKit
import NIOSSH

/// A key's public half, the way it is written in `~/.ssh/authorized_keys` on a server.
public struct AuthorizedKey: Sendable {
    /// The kind of key, then the key in base64.
    let publicKey: String
    private let comment: String

    /// The line that lets the key sign in.
    public var line: String { "\(publicKey) \(comment)" }

    public init(_ key: SecureEnclave.P256.Signing.PrivateKey, comment: String) {
        publicKey = String(openSSHPublicKey: NIOSSHPrivateKey(secureEnclaveP256Key: key).publicKey)
        self.comment = comment
    }
}
