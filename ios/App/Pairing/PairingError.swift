import Foundation

/// A problem while pairing, in words for the user.
struct PairingError: LocalizedError {
    let errorDescription: String?
}
