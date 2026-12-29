import CommonCrypto
import CryptoKit
import Foundation

/// The keys a device and a machine share while they pair. `pair/PROTOCOL.md` describes them.
enum PairingKey {
    /// The key every copy of Shoji knows. It is only good for asking whether a machine is ready.
    static func ready() throws -> P256.Signing.PrivateKey {
        try P256.Signing.PrivateKey(rawRepresentation: SHA256.hash(data: Data("shoji-pair 1 ready".utf8)))
    }

    /// The key made from the code. The machine makes the same one, so the code itself is never sent.
    /// This is slow on purpose, so that nobody can try all codes.
    @concurrent
    static func make(from code: PairingCode, username: String) async throws -> P256.Signing.PrivateKey {
        let salt = Array(SHA256.hash(data: Data("shoji-pair 1 \(username)".utf8)).prefix(8))
        var secret = [UInt8](repeating: 0, count: 32)
        let status = CCKeyDerivationPBKDF(
            CCPBKDFAlgorithm(kCCPBKDF2), code.characters, code.characters.utf8.count, salt, salt.count,
            CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256), 600_000, &secret, secret.count
        )
        guard status == kCCSuccess else { throw CryptoKitError.underlyingCoreCryptoError(error: status) }
        return try P256.Signing.PrivateKey(rawRepresentation: secret)
    }
}
