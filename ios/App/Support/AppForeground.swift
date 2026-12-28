import UIKit

enum AppForeground {
    /// Returns once the app is on screen, or right away if it already is or the task is cancelled.
    static func wait() async {
        guard UIApplication.shared.applicationState == .background else { return }
        let returns = NotificationCenter.default
            .notifications(named: UIApplication.willEnterForegroundNotification)
            .map { _ in }
        for await _ in returns { return }
    }
}
