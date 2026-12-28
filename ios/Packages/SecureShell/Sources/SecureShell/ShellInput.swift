/// What the user's side sends to a running shell.
public enum ShellInput: Sendable {
    case bytes([UInt8])
    case resize(TerminalSize)
}
