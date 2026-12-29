/// Why a device and a machine couldn't pair. Nothing is trusted or saved after any of these.
public enum PairingProblem: Error, Hashable, Sendable {
    case connection(ShellProblem)
    /// SSH works, but `npm start` isn't running for this user.
    case notWaiting
    /// The code is wrong, used or expired.
    case codeRejected
    case codeUsed
    /// The machine that shows the code isn't the one that answered.
    case wrongServer
    /// The machine couldn't change its list of keys.
    case notAdded
    /// The machine couldn't show that it knows the code.
    case unproven
    /// The machine speaks another version of pairing.
    case unsupported

    /// Reads the reply `refused <reason>`.
    init(reason: String) {
        self =
            switch reason {
            case "used": .codeUsed
            case "wrong-server": .wrongServer
            case "failed": .notAdded
            default: .unsupported
            }
    }
}
