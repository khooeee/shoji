import UIKit

/// Moves between the server list and the open sessions, and keeps each terminal until its session closes.
final class SessionNavigator {
    let navigation = UINavigationController()
    let hosts: HostStore
    let knownServers: KnownServers
    let sessions: OpenSessions
    let textSize = TextSize()

    private var screens: [ShellSession.ID: TerminalViewController] = [:]

    init(hosts: HostStore, knownServers: KnownServers) {
        self.hosts = hosts
        self.knownServers = knownServers
        sessions = OpenSessions(hosts: hosts, knownServers: knownServers)
        sessions.onClose = { [weak self] session in self?.removeScreen(of: session) }

        navigation.viewControllers = [HostListViewController(navigator: self)]
        navigation.navigationBar.prefersLargeTitles = true
        // Swiping across a terminal selects text and scrolls. The edge of the screen still goes back.
        navigation.interactiveContentPopGestureRecognizer?.isEnabled = false
    }

    func open(_ host: Host) {
        show(sessions.open(host))
    }

    func show(_ session: ShellSession) {
        let screen = screens[session.id] ?? TerminalViewController(session: session, navigator: self)
        screens[session.id] = screen
        let isOnList = navigation.viewControllers.count == 1
        navigation.setViewControllers([navigation.viewControllers[0], screen], animated: isOnList)
    }

    func showList() {
        navigation.popToRootViewController(animated: true)
    }

    /// A closed session leads back to the list and not to another one, which could get the next keystrokes.
    private func removeScreen(of session: ShellSession) {
        guard let screen = screens.removeValue(forKey: session.id) else { return }
        if navigation.topViewController === screen {
            if screen.presentedViewController != nil { navigation.dismiss(animated: true) }
            showList()
        }
        screen.sessionClosed()
    }
}
