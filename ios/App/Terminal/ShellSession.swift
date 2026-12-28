import LocalAuthentication
import Observation
import SecureShell

/// One terminal on a host: signs in, checks the server, and connects again when the connection is lost.
@Observable
final class ShellSession {
    enum State: Equatable {
        case idle
        case connecting
        case connected
        /// The connection was lost, and Shoji is trying to get it back.
        case reconnecting
        case ended
        case failed(String)
    }

    let host: Host
    private(set) var state = State.idle

    /// Asks the user whether to trust the shown identity, given the saved one if there is any.
    @ObservationIgnored var confirmTrust: (ServerIdentity, ServerIdentity?) async -> Bool = { _, _ in false }
    @ObservationIgnored var onOutput: ([UInt8]) -> Void = { _ in }
    /// A new shell is about to write after the output of a lost one.
    @ObservationIgnored var onReopen: () -> Void = {}
    @ObservationIgnored var size = TerminalSize(columns: 80, rows: 24) {
        didSet { if size != oldValue { input?.yield(.resize(size)) } }
    }

    @ObservationIgnored private let unlocker: LoginUnlocker
    @ObservationIgnored private let knownServers: KnownServers
    @ObservationIgnored private var input: AsyncStream<ShellInput>.Continuation?
    @ObservationIgnored private var task: Task<Void, Never>?

    /// Kept while the session is open, so that reconnecting doesn't ask for Face ID again.
    @ObservationIgnored private var login: ShellLogin?
    @ObservationIgnored private var retries = RetryPlan()
    @ObservationIgnored private var hasOpened = false
    /// When the current shell opened, or `nil` while there is none.
    @ObservationIgnored private var openedAt: ContinuousClock.Instant?
    @ObservationIgnored private var failureMayPass = false

    init(host: Host, hosts: HostStore, knownServers: KnownServers) {
        self.host = host
        unlocker = LoginUnlocker(hosts: hosts)
        self.knownServers = knownServers
    }

    func connect() {
        guard ![.connecting, .connected, .reconnecting].contains(state) else { return }
        state = hasOpened ? .reconnecting : .connecting
        retries = RetryPlan()
        task = Task { state = await result() }
    }

    /// Call this when the user returns to the app. iOS may have dropped the connection meanwhile,
    /// and the network may only now be back.
    func resume() {
        switch state {
        case .connected:
            input?.yield(.checkAlive)
        case .reconnecting:
            retries.restart()
        case .failed where failureMayPass:
            connect()
            retries.restart()
        default:
            break
        }
    }

    func disconnect() {
        task?.cancel()
    }

    func send(_ bytes: [UInt8]) {
        if state == .connected { input?.yield(.bytes(bytes)) }
    }

    /// Runs until the shell ends, then says how.
    private func result() async -> State {
        failureMayPass = false
        do {
            try await stayConnected()
            return .ended
        } catch is CancellationError {
            return .ended
        } catch let problem as ShellProblem {
            failureMayPass = problem.mayPass
            // The password or key may be the cause, so get it again next time.
            if !problem.mayPass { login = nil }
            return .failed(problem.message(for: host.server))
        } catch let error as LAError where [.userCancel, .systemCancel, .appCancel].contains(error.code) {
            return .failed("The key is still locked, so Shoji didn’t sign in.")
        } catch {
            return .failed(error.localizedDescription)
        }
    }

    private func stayConnected() async throws {
        while true {
            openedAt = nil
            do {
                if try await runShell() { return }
            } catch let problem as ShellProblem {
                if hasOpened {
                    state = .reconnecting
                    await AppForeground.wait()
                }
                let openFor = openedAt.map { .now - $0 }
                guard let pause = retries.pause(after: problem, openFor: openFor) else { throw problem }
                try await Task.sleep(for: pause)
            }
        }
    }

    /// Returns `false` when the user just decided to trust the server, so it is time to try again.
    private func runShell() async throws -> Bool {
        let login = if let login { login } else { try await unlocker.login(for: host) }
        self.login = login

        let (stream, continuation) = AsyncStream.makeStream(of: ShellInput.self)
        input = continuation
        defer { input = nil }

        let saved = knownServers.identity(of: host.server)
        let connection = ShellConnection(
            server: host.server, username: host.username, login: login, trusted: saved
        )
        do {
            try await connection.run(size: size, input: stream) { [weak self] event in
                await self?.receive(event)
            }
            return true
        } catch ShellProblem.untrustedServer(let shown) {
            guard await confirmTrust(shown, saved) else { throw CancellationError() }
            try knownServers.trust(shown, for: host.server)
            return false
        }
    }

    private func receive(_ event: ShellEvent) {
        switch event {
        case .opened:
            if hasOpened { onReopen() }
            hasOpened = true
            openedAt = .now
            state = .connected
            if let command = host.startCommand { send(Array("\(command)\r".utf8)) }
        case .output(let bytes):
            onOutput(bytes)
        }
    }
}
