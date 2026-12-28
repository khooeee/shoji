/// What a connection reports while it runs.
public enum ShellEvent: Sendable {
    /// Signed in, with a shell ready for input.
    case opened
    case output([UInt8])
}
