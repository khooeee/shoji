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
            "This device needs a new key. Pair again, or tap Copy Public Key in Edit Server and "
                + "add the key to ~/.ssh/authorized_keys on the server."
        }
    }
}
