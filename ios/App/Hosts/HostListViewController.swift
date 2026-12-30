import UIKit

/// The first screen: open sessions to go back to, and servers to open a new one on.
final class HostListViewController: UITableViewController {
    private let navigator: SessionNavigator
    private var hosts: HostStore { navigator.hosts }
    private var sessions: OpenSessions { navigator.sessions }
    private lazy var rows = HostListRows(table: tableView)

    init(navigator: SessionNavigator) {
        self.navigator = navigator
        super.init(style: .insetGrouped)
        title = "Shoji"
        navigationItem.leftBarButtonItem = AboutButton.make()
        navigationItem.rightBarButtonItem = UIBarButtonItem(
            systemItem: .add,
            primaryAction: UIAction { [weak self] _ in self?.addServer() }
        )
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        tableView.dataSource = rows
    }

    /// UIKit calls this again whenever a server or an open session changes.
    override func updateProperties() {
        super.updateProperties()
        rows.show(
            sessions: sessions.all.map(HostListRow.init),
            servers: hosts.hosts.map(HostListRow.init),
            animated: view.window != nil
        )
        let isEmpty = sessions.all.isEmpty && hosts.hosts.isEmpty
        contentUnavailableConfiguration = isEmpty ? emptyList : nil
    }

    private var emptyList: UIContentUnavailableConfiguration {
        var empty = UIContentUnavailableConfiguration.empty()
        empty.image = UIImage(systemName: "server.rack")
        empty.text = "No Servers"
        empty.secondaryText = "Add a server to open a terminal on it."
        empty.button = .borderedProminent()
        empty.button.title = "Add Server"
        empty.buttonProperties.primaryAction = UIAction { [weak self] _ in self?.addServer() }
        return empty
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        if let session = session(at: indexPath) {
            navigator.show(session)
        } else if let host = host(at: indexPath) {
            navigator.open(host)
        }
    }

    override func tableView(
        _ tableView: UITableView, trailingSwipeActionsConfigurationForRowAt indexPath: IndexPath
    ) -> UISwipeActionsConfiguration? {
        let actions: [UIContextualAction]
        if let session = session(at: indexPath) {
            actions = [
                action("Close", .destructive) { $0.sessions.close(session) },
                action("Rename") { $0.present(RenameSessionAlert.make(for: session), animated: true) },
            ]
        } else if let host = host(at: indexPath) {
            actions = [
                action("Delete", .destructive) { $0.delete(host) },
                action("Edit") { $0.edit(host) },
            ]
        } else {
            return nil
        }
        let configuration = UISwipeActionsConfiguration(actions: actions)
        configuration.performsFirstActionWithFullSwipe = false
        return configuration
    }

    private func action(
        _ title: String, _ style: UIContextualAction.Style = .normal,
        perform: @escaping (HostListViewController) -> Void
    ) -> UIContextualAction {
        UIContextualAction(style: style, title: title) { [weak self] _, _, done in
            if let self { perform(self) }
            // The list itself removes the row, so a failed delete leaves it in place.
            done(style == .normal)
        }
    }

    private func session(at indexPath: IndexPath) -> ShellSession? {
        guard case .session(let id) = rows.itemIdentifier(for: indexPath) else { return nil }
        return sessions.all.first { $0.id == id }
    }

    private func host(at indexPath: IndexPath) -> Host? {
        guard case .host(let id) = rows.itemIdentifier(for: indexPath) else { return nil }
        return hosts.host(id)
    }

    private func addServer() {
        present(PairingFlow(navigator: navigator).start(), animated: true)
    }

    private func edit(_ host: Host) {
        let editor = HostEditorViewController(host: host, hosts: hosts)
        present(UINavigationController(rootViewController: editor), animated: true)
    }

    private func delete(_ host: Host) {
        do {
            try hosts.delete(host.id)
        } catch {
            show(error, title: "Couldn’t Delete \(host.title)")
        }
    }
}
