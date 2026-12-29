import CryptoKit
import Foundation

/// Lets this device sign in to a machine that waits to pair. `pair/PROTOCOL.md` describes the steps.
public struct Pairing: Sendable {
    public let server: ServerAddress
    public let username: String
    /// What the machine showed. Only trust it once `finish` has returned.
    public let identity: ServerIdentity

    /// Asks a machine whether it is ready to pair. Throws a `PairingProblem` if it isn't.
    public static func begin(with server: ServerAddress, username: String) async throws -> Pairing {
        let key = try PairingKey.ready()
        let identity = try await shownIdentity(of: server, username: username, key: key)
        let pairing = Pairing(server: server, username: username, identity: identity)
        guard try await pairing.ask("ready 1", key: key, rejected: .notWaiting) == ["ready", "1"] else {
            throw PairingProblem.unsupported
        }
        return pairing
    }

    /// Adds this device's key to the machine, and checks that the machine knows the code.
    ///
    /// Throws a `PairingProblem`. Only after this returns are the server and its identity safe to save.
    public func finish(code: PairingCode, deviceKey: AuthorizedKey, device: String) async throws {
        let key = try await PairingKey.make(from: code, username: username)
        let keys = "\(identity.algorithm) \(identity.publicKey) \(deviceKey.publicKey)"
        let reply = try await ask("pair 1 \(keys) \(device)", key: key, rejected: .codeRejected)

        if reply.count == 2, reply[0] == "refused" { throw PairingProblem(reason: reply[1]) }
        guard reply.count == 3, reply[0] == "paired", reply[1] == "1" else { throw PairingProblem.unsupported }
        guard let bytes = Data(base64Encoded: reply[2]),
            let signature = try? P256.Signing.ECDSASignature(derRepresentation: bytes),
            key.publicKey.isValidSignature(signature, for: Data("shoji-pair 1 \(keys)".utf8))
        else { throw PairingProblem.unproven }
    }

    /// Connects without signing in, only to see which identity the machine shows.
    private static func shownIdentity(
        of server: ServerAddress, username: String, key: P256.Signing.PrivateKey
    ) async throws -> ServerIdentity {
        let connection = SecureConnection(
            server: server, username: username, login: .pairingKey(key), trusted: nil
        )
        do {
            _ = try await RemoteCommand(connection: connection).output(of: "ready 1")
            throw PairingProblem.unsupported  // Can't happen: no identity is accepted.
        } catch ShellProblem.untrustedServer(let shown) {
            return shown
        } catch let problem as ShellProblem {
            throw PairingProblem.connection(problem)
        }
    }

    /// Signs in with a pairing key, passes one request on, and returns the words of the reply.
    private func ask(
        _ request: String, key: P256.Signing.PrivateKey, rejected: PairingProblem
    ) async throws -> [String] {
        let connection = SecureConnection(
            server: server, username: username, login: .pairingKey(key), trusted: identity
        )
        do {
            let output = try await RemoteCommand(connection: connection).output(of: request)
            // The user's shell may print a greeting first.
            let reply = output.split(whereSeparator: \.isNewline).last ?? ""
            return reply.split(separator: " ").map(String.init)
        } catch ShellProblem.loginRejected {
            throw rejected
        } catch let problem as ShellProblem {
            throw PairingProblem.connection(problem)
        }
    }
}
