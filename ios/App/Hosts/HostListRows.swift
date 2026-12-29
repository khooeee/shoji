import UIKit

/// Fills the first screen's table. Each section is identified by its title.
final class HostListRows: UITableViewDiffableDataSource<String, HostListRow.ID> {
    private var shown: [HostListRow.ID: HostListRow] = [:]

    init(table: UITableView) {
        table.register(UITableViewCell.self, forCellReuseIdentifier: "row")
        weak var rows: HostListRows?
        super.init(tableView: table) { table, indexPath, id in
            let cell = table.dequeueReusableCell(withIdentifier: "row", for: indexPath)
            guard let row = rows?.shown[id] else { return cell }
            var content = UIListContentConfiguration.subtitleCell()
            content.text = row.title
            content.secondaryText = row.subtitle
            content.secondaryTextProperties.color = .secondaryLabel
            content.secondaryTextProperties.numberOfLines = 1
            content.image = UIImage(systemName: row.symbol)
            cell.contentConfiguration = content
            cell.accessoryType = .disclosureIndicator
            return cell
        }
        rows = self
    }

    func show(sessions: [HostListRow], servers: [HostListRow], animated: Bool) {
        let rows = sessions + servers
        let changed = rows.filter { row in shown[row.id].map { $0 != row } ?? false }
        guard !changed.isEmpty || rows.map(\.id) != snapshot().itemIdentifiers else { return }
        shown = Dictionary(uniqueKeysWithValues: rows.map { ($0.id, $0) })

        var snapshot = NSDiffableDataSourceSnapshot<String, HostListRow.ID>()
        for (title, rows) in [("Open Sessions", sessions), ("Servers", servers)] where !rows.isEmpty {
            snapshot.appendSections([title])
            snapshot.appendItems(rows.map(\.id))
        }
        snapshot.reconfigureItems(changed.map(\.id))
        apply(snapshot, animatingDifferences: animated)
    }

    override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? {
        sectionIdentifier(for: section)
    }
}
