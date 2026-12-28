import SecureShell
import SwiftTerm
import UIKit

/// A full-screen terminal for one session.
final class TerminalViewController: UIViewController {
    private let session: ShellSession
    private let terminal = TerminalView(
        frame: .zero, font: .monospacedSystemFont(ofSize: 13, weight: .regular)
    )
    private let reconnectingNote = ReconnectingNote()
    private var shownState = ShellSession.State.idle

    init(session: ShellSession) {
        self.session = session
        super.init(nibName: nil, bundle: nil)
        title = session.host.title
        navigationItem.leftBarButtonItem = UIBarButtonItem(
            systemItem: .close,
            primaryAction: UIAction { [weak self] _ in self?.close() }
        )
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .systemBackground
        setUpTerminal()
        setUpReconnectingNote()

        session.onOutput = { [weak self] bytes in self?.terminal.feed(byteArray: bytes[...]) }
        session.onReopen = { [weak self] in self?.terminal.feed(text: TerminalModes.reset) }
        session.confirmTrust = { [weak self, server = session.host.server] shown, saved in
            guard let self else { return false }
            return await ServerTrustAlert(server: server, shown: shown, saved: saved).ask(from: self)
        }
        registerForTraitChanges([UITraitUserInterfaceStyle.self]) { (self: Self, _) in
            self.applyColors()
        }
        NotificationCenter.default.addObserver(
            self, selector: #selector(returnedToApp),
            name: UIApplication.willEnterForegroundNotification, object: nil
        )
    }

    // By now the terminal has its real size, so the shell starts with it.
    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        if session.state == .idle { session.connect() }
    }

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        if navigationController?.isBeingDismissed == true { terminal.updateUiClosed() }
    }

    @objc private func returnedToApp() {
        session.resume()
    }

    /// UIKit calls this again whenever the session's state changes.
    override func updateProperties() {
        super.updateProperties()
        let state = session.state
        guard state != shownState else { return }
        shownState = state
        show(state)
    }

    private func setUpTerminal() {
        terminal.terminalDelegate = self
        terminal.contentInsetAdjustmentBehavior = .never
        // Programs often pick colors for a dark screen. This keeps them readable on a light one.
        terminal.minimumContrastRatio = 4.5
        applyColors()

        terminal.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(terminal)
        let safeArea = view.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            terminal.topAnchor.constraint(equalTo: safeArea.topAnchor),
            terminal.leadingAnchor.constraint(equalTo: safeArea.leadingAnchor, constant: 4),
            terminal.trailingAnchor.constraint(equalTo: safeArea.trailingAnchor, constant: -4),
            terminal.bottomAnchor.constraint(equalTo: view.keyboardLayoutGuide.topAnchor),
        ])
    }

    private func setUpReconnectingNote() {
        reconnectingNote.isHidden = true
        reconnectingNote.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(reconnectingNote)
        let safeArea = view.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            reconnectingNote.topAnchor.constraint(equalTo: safeArea.topAnchor, constant: 8),
            reconnectingNote.centerXAnchor.constraint(equalTo: safeArea.centerXAnchor),
        ])
    }

    /// The terminal keeps plain colors, so it needs new ones when light or dark mode changes.
    private func applyColors() {
        terminal.nativeForegroundColor = .label.resolvedColor(with: traitCollection)
        terminal.nativeBackgroundColor = .systemBackground.resolvedColor(with: traitCollection)
    }

    private func show(_ state: ShellSession.State) {
        reconnectingNote.isHidden = state != .reconnecting
        terminal.alpha = state == .reconnecting ? 0.5 : 1
        switch state {
        case .idle:
            break
        case .connecting:
            var status = UIContentUnavailableConfiguration.loading()
            status.text = "Connecting to \(session.host.title)…"
            showStatus(status)
        case .connected:
            contentUnavailableConfiguration = nil
            _ = terminal.becomeFirstResponder()
        case .reconnecting:
            contentUnavailableConfiguration = nil
        case .ended:
            close()
        case .failed(let message):
            _ = terminal.resignFirstResponder()
            var status = UIContentUnavailableConfiguration.empty()
            status.image = UIImage(systemName: "exclamationmark.triangle")
            status.text = "Not Connected"
            status.secondaryText = message
            status.button = .borderedProminent()
            status.button.title = "Try Again"
            status.buttonProperties.primaryAction = UIAction { [weak self] _ in self?.session.connect() }
            showStatus(status)
        }
    }

    /// Covers the terminal lightly, so earlier output still shows through.
    private func showStatus(_ status: UIContentUnavailableConfiguration) {
        var status = status
        status.background.visualEffect = UIBlurEffect(style: .systemThinMaterial)
        contentUnavailableConfiguration = status
    }

    private func close() {
        session.disconnect()
        presentingViewController?.dismiss(animated: true)
    }
}

extension TerminalViewController: TerminalViewDelegate {
    func send(source: TerminalView, data: ArraySlice<UInt8>) {
        session.send(Array(data))
    }

    func sizeChanged(source: TerminalView, newCols: Int, newRows: Int) {
        session.size = TerminalSize(columns: newCols, rows: newRows)
    }

    func setTerminalTitle(source: TerminalView, title: String) {
        navigationItem.subtitle = title
    }

    func hostCurrentDirectoryUpdate(source: TerminalView, directory: String?) {}
    func scrolled(source: TerminalView, position: Double) {}
    func rangeChanged(source: TerminalView, startY: Int, endY: Int) {}
}
