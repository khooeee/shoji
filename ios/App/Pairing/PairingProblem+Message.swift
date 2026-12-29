import SecureShell

extension PairingProblem {
    /// Says what went wrong and what to do about it, in words that don't need SSH knowledge.
    func message(for server: ServerAddress, username: String) -> String {
        let host = server.host
        return switch self {
        case .connection(.loginNotAllowed):
            "\(host) doesn’t let anyone sign in with a key, so Shoji can’t pair with it."
        case .connection(.connectionLost):
            "\(host) closed the connection. After a few wrong tries it may turn this device away for a "
                + "while. Wait a minute, then try again."
        case .connection(.terminalRefused):
            "\(host) let Shoji in, but didn’t let it ask to pair."
        case .connection(let problem):
            problem.message(for: server)
        case .notWaiting:
            "SSH works on \(host), but nothing there is waiting to pair with \(username). Run npm start "
                + "in shoji/pair, and check the username."
        case .codeRejected:
            "That code didn’t work. Check it, or run npm start again for a new one."
        case .codeUsed:
            "Another device just used that code. Run npm start again for a new one."
        case .wrongServer:
            "\(host) isn’t the machine that shows the code. Someone may be in between, so Shoji "
                + "didn’t save it."
        case .notAdded:
            "\(host) couldn’t add this device. Check that \(username) can change ~/.ssh/authorized_keys there."
        case .unproven:
            "\(host) couldn’t prove that it knows the code, so Shoji didn’t save it."
        case .unsupported:
            "Shoji and \(host) don’t pair in the same way. Update Shoji, and the shoji folder on \(host)."
        }
    }
}
