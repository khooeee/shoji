import CryptoKit
import Foundation
import LocalAuthentication
import SecureShell

/// The key this device signs in with. It is made inside the Secure Enclave chip and can't leave it.
struct DeviceKey {
    private static let keychain = Keychain(service: "com.khooeee.shoji.device-key")
    private static let account = "default"

    /// Only the chip that made the key can use this.
    private let sealed: Data

    static func load() throws -> DeviceKey? {
        try keychain.read(account).map(DeviceKey.init(sealed:))
    }

    static func loadOrCreate() throws -> DeviceKey {
        if let saved = try load() { return saved }
        let key = try SecureEnclave.P256.Signing.PrivateKey(accessControl: accessControl())
        try keychain.write(key.dataRepresentation, for: account)
        return DeviceKey(sealed: key.dataRepresentation)
    }

    /// The public half, to add to `~/.ssh/authorized_keys` on a server.
    func authorizedKey() throws -> AuthorizedKey {
        let key = try SecureEnclave.P256.Signing.PrivateKey(dataRepresentation: sealed)
        return AuthorizedKey(key, comment: "shoji")
    }

    /// Asks for Face ID, Touch ID or the passcode, then returns a key that can sign in.
    func unlock(reason: String) async throws -> SecureEnclave.P256.Signing.PrivateKey {
        let context = LAContext()
        _ = try await context.evaluateAccessControl(
            Self.accessControl(), operation: .useKeySign, localizedReason: reason
        )
        return try SecureEnclave.P256.Signing.PrivateKey(
            dataRepresentation: sealed, authenticationContext: context
        )
    }

    private static func accessControl() throws -> SecAccessControl {
        var error: Unmanaged<CFError>?
        let control = SecAccessControlCreateWithFlags(
            nil, kSecAttrAccessibleWhenUnlockedThisDeviceOnly, [.privateKeyUsage, .userPresence], &error
        )
        if let control { return control }
        throw error?.takeRetainedValue() ?? KeychainError(status: errSecParam)
    }
}
