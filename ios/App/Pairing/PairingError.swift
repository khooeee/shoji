import Foundation
import SecureShell

/// A problem while pairing, in words for the user.
struct PairingError: LocalizedError {
    let errorDescription: String?

    init(_ message: String) {
        errorDescription = message
    }

    init(_ problem: PairingProblem, server: ServerAddress, username: String) {
        errorDescription = problem.message(for: server, username: username)
    }
}
