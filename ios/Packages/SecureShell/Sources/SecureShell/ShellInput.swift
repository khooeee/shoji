/// What the user's side sends to a running shell.
public enum ShellInput: Sendable {
    case bytes([UInt8])
    case resize(TerminalSize)
    /// Asks the server for a sign of life. Without one, the connection counts as lost.
    case checkAlive
}
