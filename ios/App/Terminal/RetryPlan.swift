import SecureShell

/// Decides whether to connect again by itself after a problem.
///
/// Only a shell that was open is worth that. A first connection that fails shows its reason instead.
struct RetryPlan {
    private var giveUpAt: ContinuousClock.Instant?

    mutating func restart() {
        giveUpAt = .now + .seconds(30)
    }

    /// Returns how long to wait before trying again, or `nil` to give up.
    ///
    /// - Parameter openFor: How long the shell was open, or `nil` if it didn't open this time.
    mutating func pause(after problem: ShellProblem, openFor: Duration?) -> Duration? {
        // A shell that closes right away each time must not start the clock again.
        if let openFor, giveUpAt == nil || openFor > .seconds(10) {
            restart()
            return .zero
        }
        guard let giveUpAt, .now < giveUpAt, openFor != nil || problem.mayPass else { return nil }
        return .seconds(2)
    }
}
