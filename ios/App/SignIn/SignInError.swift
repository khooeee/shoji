import Foundation

/// Something is missing on this device before Shoji can sign in.
enum SignInError: LocalizedError {
    case noPassword
    case noKey

    var errorDescription: String? {
        switch self {
        case .noPassword:
            "No password is saved for this server. Edit the server to add it."
        case .noKey:
            "This device has no key yet. Edit the server, then copy the public key to it."
        }
    }
}
