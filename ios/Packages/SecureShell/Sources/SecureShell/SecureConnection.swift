import Network
import NIOCore
import NIOSSH
import NIOTransportServices

/// One SSH connection to one server, used for one thing: a shell or a command.
struct SecureConnection: Sendable {
    typealias Session = NIOAsyncChannel<SSHChannelData, SSHChannelData>

    let server: ServerAddress
    let username: String
    let login: ShellLogin
    /// The only identity to accept. With any other, or with `nil`, nothing is sent to sign in.
    let trusted: ServerIdentity?

    /// Connects, signs in, runs `body` with the open session, and closes it when done or cancelled.
    func run<Result: Sendable>(
        _ purpose: SessionStarter.Purpose,
        timeout: Duration? = nil,
        _ body: (Session, ConnectionMonitor) async throws -> Result
    ) async throws -> Result {
        let monitor = ConnectionMonitor()
        let deadline = timeout.map { monitor.scheduleTimeout(after: $0) }
        defer {
            deadline?.cancel()
            monitor.close()
        }
        let result: Result
        do {
            result = try await withTaskCancellationHandler {
                let session = try await open(purpose, monitor: monitor)
                return try await body(session, monitor)
            } onCancel: {
                monitor.close()
            }
        } catch {
            try Task.checkCancellation()
            throw monitor.problem ?? ShellProblem(error)
        }
        try Task.checkCancellation()
        return result
    }

    /// Connects, signs in, and starts what `purpose` asks for. The caller closes it through `monitor`.
    private func open(_ purpose: SessionStarter.Purpose, monitor: ConnectionMonitor) async throws -> Session {
        let deadline = monitor.scheduleTimeout(after: .seconds(20))
        defer { deadline.cancel() }

        let tcp = NWProtocolTCP.Options()
        tcp.noDelay = true
        tcp.enableKeepalive = true
        tcp.keepaliveIdle = 30
        tcp.keepaliveInterval = 10
        tcp.keepaliveCount = 3

        let session = try await NIOTSConnectionBootstrap(group: NIOTSEventLoopGroup.singleton)
            .tcpOptions(tcp)
            .connectTimeout(.seconds(30))  // The deadline above comes first.
            .connect(host: server.host, port: server.port) { channel in
                channel.eventLoop.makeCompletedFuture {
                    try start(purpose, on: channel, monitor: monitor)
                }
            }
        return try await session.get()
    }

    /// Sets up SSH on a new connection. The session opens after the server check and the login.
    private func start(
        _ purpose: SessionStarter.Purpose, on channel: any Channel, monitor: ConnectionMonitor
    ) throws -> EventLoopFuture<Session> {
        let configuration = SSHClientConfiguration(
            userAuthDelegate: LoginAttempt(username: username, login: login),
            serverAuthDelegate: ServerIdentityCheck(trusted: trusted)
        )
        let ssh = NIOSSHHandler(
            role: .client(configuration),
            allocator: channel.allocator,
            inboundChildChannelInitializer: nil
        )
        try channel.pipeline.syncOperations.addHandlers([ssh, monitor])

        let opened = channel.eventLoop.makePromise(of: (any Channel).self)
        ssh.createChannel(opened) { session, _ in
            session.eventLoop.makeCompletedFuture {
                try session.pipeline.syncOperations.addHandlers([
                    AliveCheck(monitor: monitor), SessionStarter(purpose),
                ])
            }
        }
        return opened.futureResult.flatMap { session in
            do {
                let starter = try session.pipeline.syncOperations.handler(type: SessionStarter.self)
                guard let started = starter.started else { throw ShellProblem.connectionLost }
                return started.flatMapThrowing { try Session(wrappingChannelSynchronously: session) }
            } catch {
                return session.eventLoop.makeFailedFuture(error)
            }
        }
    }
}
