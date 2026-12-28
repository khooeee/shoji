import CryptoKit
import Foundation
import NIOSSH

/// The public key a server proves it holds, in a form that can be saved and compared.
public struct ServerIdentity: Hashable, Codable, Sendable {
    public let algorithm: String
    /// The key in base64, as it appears in a `known_hosts` file.
    public let publicKey: String

    init(_ key: NIOSSHPublicKey) {
        let parts = String(openSSHPublicKey: key).split(separator: " ")
        algorithm = String(parts[0])
        publicKey = String(parts[1])
    }

    /// Written the way `ssh-keygen -l` prints it, so the two can be compared by eye.
    public var fingerprint: String {
        let digest = SHA256.hash(data: Data(base64Encoded: publicKey) ?? Data())
        let encoded = Data(digest).base64EncodedString()
        return "SHA256:" + encoded.trimmingCharacters(in: ["="])
    }
}
