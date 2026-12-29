extension ShellSession {
    /// A few words about the session, to show under its name.
    var status: String {
        switch state {
        case .idle, .connecting: "Connecting…"
        case .untrusted: "Waiting for Your Answer"
        case .connected: shellTitle.isEmpty ? host.subtitle : shellTitle
        case .reconnecting: "Reconnecting…"
        case .ended: "Ended"
        case .failed: "Not Connected"
        }
    }

    /// The name of a system image that goes with the status.
    var symbol: String {
        switch state {
        case .idle, .connecting, .reconnecting: "arrow.trianglehead.2.clockwise.rotate.90"
        case .connected: "terminal"
        case .untrusted: "questionmark.circle"
        case .ended, .failed: "exclamationmark.triangle"
        }
    }
}
