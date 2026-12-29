import CryptoKit
import Foundation
import SecureShell
import Security

/// The key this device signs in with. It is made inside the Secure Enclave chip and can't leave it.
enum DeviceKey {
    private static let keychain = Keychain(service: "com.khooeee.shoji.device-key")
    // The old "default" key requires user presence for every signature, even after an upgrade.
    private static let account = "when-unlocked"

    static func load() throws -> SecureEnclave.P256.Signing.PrivateKey? {
        guard let sealed = try keychain.read(account) else { return nil }
        return try SecureEnclave.P256.Signing.PrivateKey(dataRepresentation: sealed)
    }

    /// Create a key only when pairing or copying the public key to a server.
    static func authorizedKey() throws -> AuthorizedKey {
        let key = try load() ?? create()
        return AuthorizedKey(key, comment: "shoji")
    }

    private static func create() throws -> SecureEnclave.P256.Signing.PrivateKey {
        let key = try SecureEnclave.P256.Signing.PrivateKey(accessControl: accessControl())
        try keychain.write(key.dataRepresentation, for: account)
        return key
    }

    private static func accessControl() throws -> SecAccessControl {
        var error: Unmanaged<CFError>?
        let control = SecAccessControlCreateWithFlags(
            nil, kSecAttrAccessibleWhenUnlockedThisDeviceOnly, .privateKeyUsage, &error
        )
        if let control { return control }
        throw error?.takeRetainedValue() ?? KeychainError(status: errSecParam)
    }
}
