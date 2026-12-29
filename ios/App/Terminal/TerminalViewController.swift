import SecureShell
import SwiftTerm
import UIKit

/// The terminal of one session. It stays around while other screens show, and so does its output.
final class TerminalViewController: UIViewController {
    private let session: ShellSession
    private let navigator: SessionNavigator
    private let terminal = TerminalView(frame: .zero, font: nil)
    private let reconnectingNote = ReconnectingNote()
    private var shownState = ShellSession.State.idle
    private var isOnScreen = false
    private var isAskingAboutServer = false

    init(session: ShellSession, navigator: SessionNavigator) {
        self.session = session
        self.navigator = navigator
        super.init(nibName: nil, bundle: nil)
        navigationItem.largeTitleDisplayMode = .never
        navigationItem.titleMenuProvider = { [session, unowned navigator] _ in
            SessionMenu.make(for: session, navigator: navigator)
        }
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
        registerForTraitChanges([UITraitUserInterfaceStyle.self]) { (self: Self, _) in
            self.applyColors()
        }
    }

    // By now the terminal has its real size, so the shell starts with it.
    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        isOnScreen = true
        switch session.state {
        case .idle: session.connect()
        case .connected: focusTerminal()
        case .untrusted: askAboutServer()
        default: break
        }
    }

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        isOnScreen = false
        // A first connection that failed leaves nothing to come back to.
        if case .failed = session.state, !session.hasOpened, isMovingFromParent {
            navigator.sessions.close(session)
        }
    }

    func sessionClosed() {
        terminal.updateUiClosed()
    }

    /// UIKit calls this again whenever something it reads here changes.
    override func updateProperties() {
        super.updateProperties()
        title = session.name
        navigationItem.subtitle = session.shellTitle
        let font = UIFont.monospacedSystemFont(ofSize: CGFloat(navigator.textSize.points), weight: .regular)
        if terminal.font != font { terminal.font = font }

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
        terminal.addGestureRecognizer(TextSizePinch(navigator.textSize))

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
        case .idle, .ended:
            break
        case .untrusted:
            askAboutServer()
        case .connecting:
            var status = UIContentUnavailableConfiguration.loading()
            status.text = "Connecting to \(session.host.title)…"
            showStatus(status)
        case .connected:
            contentUnavailableConfiguration = nil
            focusTerminal()
        case .reconnecting:
            contentUnavailableConfiguration = nil
        case .failed(let message):
            _ = terminal.resignFirstResponder()
            var status = UIContentUnavailableConfiguration.empty()
            status.image = UIImage(systemName: "exclamationmark.triangle")
            status.text = "Not Connected"
            status.secondaryText = message
            status.button = .borderedProminent()
            status.button.title = "Try Again"
            status.buttonProperties.primaryAction = UIAction { [weak self] _ in self?.session.connect() }
            status.secondaryButton = .plain()
            status.secondaryButton.title = "Close Session"
            status.secondaryButtonProperties.primaryAction = UIAction { [weak self] _ in
                guard let self else { return }
                navigator.sessions.close(session)
            }
            showStatus(status)
        }
    }

    /// Brings up the keyboard, unless something else is using it.
    private func focusTerminal() {
        if isOnScreen, presentedViewController == nil { _ = terminal.becomeFirstResponder() }
    }

    /// Covers the terminal lightly, so earlier output still shows through.
    private func showStatus(_ status: UIContentUnavailableConfiguration) {
        var status = status
        status.background.visualEffect = UIBlurEffect(style: .systemThinMaterial)
        contentUnavailableConfiguration = status
    }

    /// Waits until this terminal is on screen, because the question needs a place to appear.
    private func askAboutServer() {
        guard case .untrusted(let shown, let saved) = session.state, isOnScreen, !isAskingAboutServer
        else { return }
        isAskingAboutServer = true
        Task {
            let alert = ServerTrustAlert(server: session.host.server, shown: shown, saved: saved)
            session.answerTrust(await alert.ask(from: presentedViewController ?? self))
            isAskingAboutServer = false
        }
    }
}

extension TerminalViewController: SessionCommands {
    override func canPerformAction(_ action: Selector, withSender sender: Any?) -> Bool {
        switch action {
        case #selector(newSession), #selector(renameSession):
            presentedViewController == nil
        case #selector(showNextSession), #selector(showPreviousSession):
            presentedViewController == nil && navigator.sessions.all.count > 1
        default:
            super.canPerformAction(action, withSender: sender)
        }
    }

    func newSession(_ sender: Any?) {
        navigator.showList()
    }

    func renameSession(_ sender: Any?) {
        present(RenameSessionAlert.make(for: session), animated: true)
    }

    func showNextSession(_ sender: Any?) {
        navigator.sessions.neighbor(of: session, offset: 1).map(navigator.show)
    }

    func showPreviousSession(_ sender: Any?) {
        navigator.sessions.neighbor(of: session, offset: -1).map(navigator.show)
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
        session.shellTitle = title
    }

    func hostCurrentDirectoryUpdate(source: TerminalView, directory: String?) {}
    func scrolled(source: TerminalView, position: Double) {}
    func rangeChanged(source: TerminalView, startY: Int, endY: Int) {}
}
