import UIKit

/// The first screen: the user's servers. Tapping one connects to it.
final class HostListViewController: UITableViewController {
    private let hosts: HostStore
    private let knownServers: KnownServers
    private lazy var rows = makeRows()
    private var shownHosts: [Host]?

    init(hosts: HostStore, knownServers: KnownServers) {
        self.hosts = hosts
        self.knownServers = knownServers
        super.init(style: .insetGrouped)
        title = "Shoji"
        navigationItem.rightBarButtonItem = UIBarButtonItem(
            systemItem: .add,
            primaryAction: UIAction { [weak self] _ in self?.edit(Host()) }
        )
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        tableView.register(UITableViewCell.self, forCellReuseIdentifier: "host")
        tableView.dataSource = rows
    }

    /// UIKit calls this again whenever the list of hosts changes.
    override func updateProperties() {
        super.updateProperties()
        guard hosts.hosts != shownHosts else { return }
        shownHosts = hosts.hosts

        let ids = hosts.hosts.map(\.id)
        let old = Set(rows.snapshot().itemIdentifiers)
        var snapshot = NSDiffableDataSourceSnapshot<Int, Host.ID>()
        snapshot.appendSections([0])
        snapshot.appendItems(ids)
        snapshot.reconfigureItems(ids.filter(old.contains))
        rows.apply(snapshot, animatingDifferences: view.window != nil)
        contentUnavailableConfiguration = ids.isEmpty ? emptyList : nil
    }

    private var emptyList: UIContentUnavailableConfiguration {
        var empty = UIContentUnavailableConfiguration.empty()
        empty.image = UIImage(systemName: "server.rack")
        empty.text = "No Servers"
        empty.secondaryText = "Add a server to open a terminal on it."
        empty.button = .borderedProminent()
        empty.button.title = "Add Server"
        empty.buttonProperties.primaryAction = UIAction { [weak self] _ in self?.edit(Host()) }
        return empty
    }

    private func makeRows() -> UITableViewDiffableDataSource<Int, Host.ID> {
        UITableViewDiffableDataSource(tableView: tableView) { [hosts] table, indexPath, id in
            let cell = table.dequeueReusableCell(withIdentifier: "host", for: indexPath)
            var content = UIListContentConfiguration.subtitleCell()
            content.text = hosts.host(id)?.title
            content.secondaryText = hosts.host(id)?.subtitle
            content.secondaryTextProperties.color = .secondaryLabel
            content.image = UIImage(systemName: "terminal")
            cell.contentConfiguration = content
            return cell
        }
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        guard let host = host(at: indexPath) else { return }
        let session = ShellSession(host: host, hosts: hosts, knownServers: knownServers)
        let navigation = UINavigationController(rootViewController: TerminalViewController(session: session))
        navigation.modalPresentationStyle = .fullScreen
        present(navigation, animated: true)
    }

    override func tableView(
        _ tableView: UITableView, trailingSwipeActionsConfigurationForRowAt indexPath: IndexPath
    ) -> UISwipeActionsConfiguration? {
        guard let host = host(at: indexPath) else { return nil }
        let delete = UIContextualAction(style: .destructive, title: "Delete") { [weak self] _, _, done in
            done(self?.delete(host) ?? false)
        }
        let edit = UIContextualAction(style: .normal, title: "Edit") { [weak self] _, _, done in
            self?.edit(host)
            done(true)
        }
        let actions = UISwipeActionsConfiguration(actions: [delete, edit])
        actions.performsFirstActionWithFullSwipe = false
        return actions
    }

    private func host(at indexPath: IndexPath) -> Host? {
        rows.itemIdentifier(for: indexPath).flatMap(hosts.host)
    }

    private func edit(_ host: Host) {
        let editor = HostEditorViewController(host: host, hosts: hosts)
        present(UINavigationController(rootViewController: editor), animated: true)
    }

    private func delete(_ host: Host) -> Bool {
        do {
            try hosts.delete(host.id)
            return true
        } catch {
            show(error, title: "Couldn’t Delete \(host.title)")
            return false
        }
    }
}
