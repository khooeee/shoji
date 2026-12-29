import SecureShell
import UIKit

/// One screen of pairing: a field to fill in, and a button that asks the machine before going on.
final class PairingStepViewController: UITableViewController {
    /// Another way to go on, shown below the field. It gets what is typed so far.
    typealias Alternative = (title: String, action: (String) -> Void)

    var field: UITextField { row.field }

    private let help: String
    private let isComplete: (String) -> Bool
    private let submit: (String) async throws -> Void
    private let alternative: Alternative?
    private lazy var row = TextFieldCell(label: label, placeholder: placeholder) { [weak self] in
        self?.updateButton()
    }
    private let alternativeRow = UITableViewCell()
    private let label: String
    private let placeholder: String
    private let button: UIBarButtonItem
    private var task: Task<Void, Never>?

    init(
        title: String, label: String, placeholder: String, help: String, button: String,
        isComplete: @escaping (String) -> Bool,
        submit: @escaping (String) async throws -> Void,
        alternative: Alternative? = nil
    ) {
        self.label = label
        self.placeholder = placeholder
        self.help = help
        self.button = UIBarButtonItem(title: button)
        self.isComplete = isComplete
        self.submit = submit
        self.alternative = alternative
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
        field.enablesReturnKeyAutomatically = true
        field.addAction(UIAction { [weak self] _ in self?.goOn() }, for: .primaryActionTriggered)

        var content = UIListContentConfiguration.cell()
        content.text = alternative?.title
        content.textProperties.color = .tintColor
        alternativeRow.contentConfiguration = content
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

    override func numberOfSections(in tableView: UITableView) -> Int { alternative == nil ? 1 : 2 }

    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int { 1 }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        indexPath.section == 0 ? row : alternativeRow
    }

    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        section == 0 ? help : nil
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        if indexPath.section == 1, task == nil { alternative?.action(field.text ?? "") }
    }

    // MARK: Going on

    private func updateButton() {
        button.isEnabled = isComplete(field.text ?? "")
    }

    private func goOn() {
        let typed = field.text ?? ""
        guard task == nil, isComplete(typed) else { return }
        show(isBusy: true)
        task = Task {
            do {
                try await submit(typed)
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
            return
        }
        let spinner = UIActivityIndicatorView(style: .medium)
        spinner.startAnimating()
        navigationItem.rightBarButtonItem = UIBarButtonItem(customView: spinner)
    }
}
