import UIKit

/// A form to add or change a server.
final class HostEditorViewController: UITableViewController {
    private let host: Host
    private let hosts: HostStore
    private let hasPassword: Bool

    private lazy var name = row("Name", "Optional", host.name)
    private lazy var address = row("Address", "example.com", host.address)
    private lazy var port = row("Port", "22", host.port == 22 ? "" : String(host.port))
    private lazy var username = row("Username", "Required", host.username)
    private lazy var password = row("Password", hasPassword ? "Saved" : "Required")
    private lazy var signIn = SignInPickerCell(method: host.signIn) { [weak self] in
        self?.signInChanged()
    }
    private let copyKey = UITableViewCell()
    private lazy var startCommand = row("Start Command", "Optional", host.startCommand ?? "")

    init(host: Host, hosts: HostStore) {
        self.host = host
        self.hosts = hosts
        hasPassword = (try? hosts.password(for: host.id)) != nil
        super.init(style: .insetGrouped)

        title = hosts.host(host.id) == nil ? "New Server" : "Edit Server"
        navigationItem.leftBarButtonItem = UIBarButtonItem(
            systemItem: .cancel,
            primaryAction: UIAction { [weak self] _ in self?.dismiss(animated: true) }
        )
        navigationItem.rightBarButtonItem = UIBarButtonItem(
            systemItem: .save,
            primaryAction: UIAction { [weak self] _ in self?.save() }
        )
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        name.field.autocapitalizationType = .words
        address.field.keyboardType = .URL
        port.field.keyboardType = .numberPad
        username.field.textContentType = .username
        password.field.textContentType = .password
        password.field.isSecureTextEntry = true
        startCommand.suggest(Host.suggestedStartCommands, label: "Suggested Start Commands")
        showCopyKey(title: "Copy Public Key")
        updateSave()
    }

    // MARK: Rows

    private var sections: [[UITableViewCell]] {
        [
            [name, address, port, username],
            [signIn, signIn.method == .password ? password : copyKey],
            [startCommand],
        ]
    }

    override func numberOfSections(in tableView: UITableView) -> Int { sections.count }

    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        sections[section].count
    }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        sections[indexPath.section][indexPath.row]
    }

    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        switch section {
        case 1: signInFooter
        case 2:
            "Runs each time Shoji connects. tmux new -As session brings you back to where you were, "
                + "if the server has tmux."
        default: nil
        }
    }

    private var signInFooter: String {
        switch signIn.method {
        case .password:
            "The password is kept in this device’s Keychain."
        case .key:
            "Add the public key as a new line in ~/.ssh/authorized_keys on the server. The private key "
                + "never leaves this device and works only while it’s unlocked."
        }
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        if sections[indexPath.section][indexPath.row] === copyKey { copyPublicKey() }
    }

    private func row(_ label: String, _ placeholder: String, _ value: String = "") -> TextFieldCell {
        TextFieldCell(label: label, placeholder: placeholder, value: value) { [weak self] in
            self?.updateSave()
        }
    }

    // MARK: Signing in

    private func signInChanged() {
        view.endEditing(true)
        tableView.reloadSections([1], with: .automatic)
        updateSave()
    }

    private func showCopyKey(title: String) {
        var content = UIListContentConfiguration.cell()
        content.text = title
        content.textProperties.color = .tintColor
        content.image = UIImage(systemName: "key")
        copyKey.contentConfiguration = content
    }

    private func copyPublicKey() {
        do {
            UIPasteboard.general.string = try DeviceKey.authorizedKey().line
            showCopyKey(title: "Public Key Copied")
        } catch {
            show(error, title: "Couldn’t Make a Key")
        }
    }

    // MARK: Saving

    /// The host as entered, or `nil` while something required is missing.
    private var entered: Host? {
        var host = host
        host.name = text(name)
        host.address = text(address)
        host.username = text(username)
        host.signIn = signIn.method
        host.startCommand = text(startCommand).isEmpty ? nil : text(startCommand)
        host.port = text(port).isEmpty ? 22 : Int(text(port)) ?? 0
        let hasLogin = host.signIn == .key || hasPassword || password.field.text?.isEmpty == false
        let isComplete = !host.address.isEmpty && !host.username.isEmpty && hasLogin
        return isComplete && (1...65535).contains(host.port) ? host : nil
    }

    private func text(_ row: TextFieldCell) -> String {
        (row.field.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func updateSave() {
        navigationItem.rightBarButtonItem?.isEnabled = entered != nil
    }

    private func save() {
        guard let entered else { return }
        let typed = password.field.text ?? ""
        do {
            try hosts.save(entered, password: entered.signIn == .password && !typed.isEmpty ? typed : nil)
            dismiss(animated: true)
        } catch {
            show(error, title: "Couldn’t Save")
        }
    }
}
