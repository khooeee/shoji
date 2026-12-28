import LocalAuthentication
import Observation
import SecureShell

/// One terminal's connection to a host: signs in, checks the server and reports how it is going.
@Observable
final class ShellSession {
    enum State: Equatable {
        case idle
        case connecting
        case connected
        case ended
        case failed(String)
    }

    let host: Host
    private(set) var state = State.idle

    /// Asks the user whether to trust the shown identity, given the saved one if there is any.
    @ObservationIgnored var confirmTrust: (ServerIdentity, ServerIdentity?) async -> Bool = { _, _ in false }
    @ObservationIgnored var onOutput: ([UInt8]) -> Void = { _ in }
    @ObservationIgnored var size = TerminalSize(columns: 80, rows: 24) {
        didSet { if size != oldValue { input?.yield(.resize(size)) } }
    }

    @ObservationIgnored private let hosts: HostStore
    @ObservationIgnored private let knownServers: KnownServers
    @ObservationIgnored private var input: AsyncStream<ShellInput>.Continuation?
    @ObservationIgnored private var task: Task<Void, Never>?

    init(host: Host, hosts: HostStore, knownServers: KnownServers) {
        self.host = host
        self.hosts = hosts
        self.knownServers = knownServers
    }

    func connect() {
        guard state != .connecting, state != .connected else { return }
        state = .connecting
        task = Task { state = await result() }
    }

    func disconnect() {
        task?.cancel()
    }

    func send(_ bytes: [UInt8]) {
        if state == .connected { input?.yield(.bytes(bytes)) }
    }

    /// Runs until the shell ends, then says how.
    private func result() async -> State {
        do {
            let login = try await login()
            while try await !run(login) {}
            return .ended
        } catch is CancellationError {
            return .ended
        } catch let problem as ShellProblem {
            return .failed(problem.message(for: host.server))
        } catch let error as LAError where [.userCancel, .systemCancel, .appCancel].contains(error.code) {
            return .failed("The key is still locked, so Shoji didn’t sign in.")
        } catch {
            return .failed(error.localizedDescription)
        }
    }

    private func login() async throws -> ShellLogin {
        switch host.signIn {
        case .password:
            guard let password = try hosts.password(for: host.id) else { throw SignInError.noPassword }
            return .password(password)
        case .key:
            guard let key = try DeviceKey.load() else { throw SignInError.noKey }
            return .key(try await key.unlock(reason: "Sign in to \(host.title)"))
        }
    }

    /// Returns `false` when the user just decided to trust the server, so it is time to try again.
    private func run(_ login: ShellLogin) async throws -> Bool {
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
        case .opened: state = .connected
        case .output(let bytes): onOutput(bytes)
        }
    }
}
