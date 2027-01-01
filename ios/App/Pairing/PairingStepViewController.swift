import UIKit

/// One screen of pairing: a field to fill in, and a button that asks the machine before going on.
final class PairingStepViewController: UITableViewController {
    /// Another way to go on, in a row above or below the field. It gets what is typed so far.
    typealias Choice = (title: String, symbol: String?, action: (String) -> Void)

    private static let choiceReuseID = "choice"

    var field: UITextField { row.field }

    private let help: String
    private let isComplete: (String) -> Bool
    private let submit: (String) async throws -> Void
    private lazy var row = TextFieldCell(label: label, placeholder: placeholder) { [weak self] in
        self?.updateButton()
    }
    private enum Section {
        case choices([Choice])
        case field
    }
    private let sections: [Section]
    private let label: String
    private let placeholder: String
    private let button = UIBarButtonItem()
    private var task: Task<Void, Never>?

    init(
        title: String, label: String, placeholder: String, help: String, button: String,
        isComplete: @escaping (String) -> Bool,
        submit: @escaping (String) async throws -> Void,
        above: [Choice] = [], below: Choice? = nil
    ) {
        self.label = label
        self.placeholder = placeholder
        self.help = help
        self.isComplete = isComplete
        self.submit = submit
        var sections: [Section] = []
        if !above.isEmpty { sections.append(.choices(above)) }
        sections.append(.field)
        if let below { sections.append(.choices([below])) }
        self.sections = sections
        super.init(style: .insetGrouped)
        self.title = title
        self.button.style = .prominent
        self.button.primaryAction = UIAction(title: button) { [weak self] _ in self?.goOn() }
        navigationItem.rightBarButtonItem = self.button
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        tableView.register(UITableViewCell.self, forCellReuseIdentifier: Self.choiceReuseID)
        field.enablesReturnKeyAutomatically = true
        field.addAction(UIAction { [weak self] _ in self?.goOn() }, for: .primaryActionTriggered)
        updateButton()
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        field.becomeFirstResponder()
    }

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        task?.cancel()
    }

    // MARK: Rows

    override func numberOfSections(in tableView: UITableView) -> Int { sections.count }

    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        switch sections[section] {
        case .choices(let items): items.count
        case .field: 1
        }
    }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        switch sections[indexPath.section] {
        case .choices(let items):
            let cell = tableView.dequeueReusableCell(withIdentifier: Self.choiceReuseID, for: indexPath)
            let choice = items[indexPath.row]
            cell.contentConfiguration = UIListContentConfiguration.action(title: choice.title, symbol: choice.symbol)
            return cell
        case .field:
            return row
        }
    }

    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        if case .field = sections[section] { help } else { nil }
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        guard task == nil, case .choices(let items) = sections[indexPath.section] else { return }
        items[indexPath.row].action(field.text ?? "")
    }

    // MARK: Going on

    private func updateButton() {
        button.isEnabled = isComplete(field.text ?? "")
    }

    private func goOn() {
        let typed = field.text ?? ""
        guard isComplete(typed) else { return }
        run { [submit] in try await submit(typed) }
    }

    /// Shows that Shoji is busy until `work` is done, and what went wrong if it fails.
    func run(_ work: @escaping () async throws -> Void) {
        guard task == nil else { return }
        show(isBusy: true)
        task = Task {
            do {
                try await work()
            } catch is CancellationError {
                // The user has left this screen.
            } catch {
                show(error, title: "Couldn’t Pair")
            }
            task = nil
            show(isBusy: false)
        }
    }

    private func show(isBusy: Bool) {
        field.isEnabled = !isBusy
        guard isBusy else {
            navigationItem.rightBarButtonItem = button
            updateButton()
            return
        }
        let spinner = UIActivityIndicatorView(style: .medium)
        spinner.startAnimating()
        navigationItem.rightBarButtonItem = UIBarButtonItem(customView: spinner)
    }
}
