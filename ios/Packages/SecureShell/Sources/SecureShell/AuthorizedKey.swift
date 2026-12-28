import CryptoKit
import NIOSSH

/// The line that lets a key sign in, once it is in `~/.ssh/authorized_keys` on a server.
public struct AuthorizedKey: Sendable {
    public let line: String

    public init(_ key: SecureEnclave.P256.Signing.PrivateKey, comment: String) {
        let publicKey = NIOSSHPrivateKey(secureEnclaveP256Key: key).publicKey
        line = String(openSSHPublicKey: publicKey) + " " + comment
    }
}
