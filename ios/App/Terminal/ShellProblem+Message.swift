import SecureShell

extension ShellProblem {
    /// Says what went wrong and what to check, in words that don't need SSH knowledge.
    func message(for server: ServerAddress) -> String {
        let host = server.host
        return switch self {
        case .untrustedServer:
            "\(host) isn’t the server you trust."
        case .loginRejected(.password):
            "The server didn’t accept this username and password."
        case .loginRejected(.key):
            "The server didn’t accept this device’s key. Check the username, then pair again or add "
                + "the current public key to ~/.ssh/authorized_keys on the server."
        case .loginNotAllowed(.password):
            "This server doesn’t accept passwords. Edit the server to sign in with a key."
        case .loginNotAllowed(.key):
            "This server doesn’t accept keys. Edit the server to sign in with a password."
        case .serverNotFound:
            "Can’t find \(host). Check the address and your network."
        case .refused:
            "\(host) is there, but refused port \(server.port). Check the port, and that SSH is running."
        case .noAnswer:
            "\(host) didn’t answer. Check the address, and that you’re on the right network. If it’s on "
                + "your local network, also check that Shoji is allowed under Settings > Privacy & "
                + "Security > Local Network."
        case .localNetworkDenied:
            "Shoji isn’t allowed to use your local network. Turn it on under Settings > Privacy & "
                + "Security > Local Network."
        case .unsupportedServer:
            "\(host) only offers security methods Shoji doesn’t support. It may need an update, or an "
                + "Ed25519 or ECDSA host key."
        case .terminalRefused:
            "You’re signed in, but the server didn’t open a terminal for this user."
        case .connectionLost:
            "The connection to \(host) was lost."
        case .other(let reason):
            reason
        }
    }
}
