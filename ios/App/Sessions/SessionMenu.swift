import UIKit

/// The menu under a terminal's title: the open sessions, and what to do with the one on screen.
enum SessionMenu {
    static func make(for current: ShellSession, navigator: SessionNavigator) -> UIMenu {
        let open = navigator.sessions.all.map { session in
            UIAction(
                title: session.name,
                subtitle: session.status,
                image: UIImage(systemName: session.symbol),
                state: session === current ? .on : .off
            ) { _ in navigator.show(session) }
        }
        let servers = navigator.hosts.hosts.map { host in
            UIAction(title: host.title, subtitle: host.subtitle) { _ in navigator.open(host) }
        }
        let new = UIMenu(title: "New Session", image: UIImage(systemName: "plus"), children: servers)
        let rename = UIAction(title: "Rename…", image: UIImage(systemName: "pencil")) { _ in
            navigator.navigation.present(RenameSessionAlert.make(for: current), animated: true)
        }
        let close = UIAction(
            title: "Close Session", image: UIImage(systemName: "xmark"), attributes: .destructive
        ) { _ in navigator.sessions.close(current) }

        return UIMenu(children: [
            UIMenu(options: .displayInline, children: open),
            UIMenu(options: .displayInline, children: servers.isEmpty ? [rename] : [new, rename]),
            UIMenu(options: .displayInline, children: [close]),
        ])
    }
}
