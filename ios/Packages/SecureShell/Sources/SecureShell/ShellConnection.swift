import Network
import NIOCore
import NIOSSH
import NIOTransportServices

/// One SSH connection to one server, running a login shell in a terminal.
public struct ShellConnection: Sendable {
    private typealias Shell = NIOAsyncChannel<SSHChannelData, SSHChannelData>

    private let server: ServerAddress
    private let username: String
    private let login: ShellLogin
    private let trusted: ServerIdentity?

    /// - Parameter trusted: The only identity to accept. With any other, or with `nil`, `run` throws
    ///   `ShellProblem.untrustedServer` before signing in.
    public init(server: ServerAddress, username: String, login: ShellLogin, trusted: ServerIdentity?) {
        self.server = server
        self.username = username
        self.login = login
        self.trusted = trusted
    }

    /// Connects, then passes input and output along until the shell ends. Cancel the task to disconnect.
    ///
    /// Throws a `ShellProblem`, or `CancellationError` when cancelled. The next output waits until
    /// `onEvent` returns, so a busy server can't flood the caller.
    @concurrent
    public func run(
        size: TerminalSize,
        input: AsyncStream<ShellInput>,
        onEvent: @Sendable (ShellEvent) async -> Void
    ) async throws {
        let monitor = ConnectionMonitor()
        defer { monitor.close() }
        do {
            try await withTaskCancellationHandler {
                let shell = try await open(size: size, monitor: monitor)
                await onEvent(.opened)
                try await exchange(with: shell, input: input, onEvent: onEvent)
            } onCancel: {
                monitor.close()
            }
        } catch {
            try Task.checkCancellation()
            throw monitor.problem ?? ShellProblem(error)
        }
        try Task.checkCancellation()
    }

    private func open(size: TerminalSize, monitor: ConnectionMonitor) async throws -> Shell {
        let deadline = Task {
            try await Task.sleep(for: .seconds(20))
            monitor.timeOut()
        }
        defer { deadline.cancel() }

        let tcp = NWProtocolTCP.Options()
        tcp.noDelay = true
        tcp.enableKeepalive = true
        tcp.keepaliveIdle = 30
        tcp.keepaliveInterval = 10
        tcp.keepaliveCount = 3

        let shell = try await NIOTSConnectionBootstrap(group: NIOTSEventLoopGroup.singleton)
            .tcpOptions(tcp)
            .connectTimeout(.seconds(30))  // The deadline above comes first.
            .connect(host: server.host, port: server.port) { channel in
                channel.eventLoop.makeCompletedFuture {
                    try requestShell(on: channel, size: size, monitor: monitor)
                }
            }
        return try await shell.get()
    }

    /// Sets up SSH on a new connection. The shell opens after the server check and the login.
    private func requestShell(
        on channel: any Channel, size: TerminalSize, monitor: ConnectionMonitor
    ) throws -> EventLoopFuture<Shell> {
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
        ssh.createChannel(opened) { shell, _ in
            shell.eventLoop.makeCompletedFuture {
                try shell.pipeline.syncOperations.addHandlers([
                    AliveCheck(monitor: monitor), ShellStarter(size: size),
                ])
            }
        }
        return opened.futureResult.flatMap { shell in
            do {
                let starter = try shell.pipeline.syncOperations.handler(type: ShellStarter.self)
                guard let started = starter.started else { throw ShellProblem.connectionLost }
                return started.flatMapThrowing { try Shell(wrappingChannelSynchronously: shell) }
            } catch {
                return shell.eventLoop.makeFailedFuture(error)
            }
        }
    }

    private func exchange(
        with shell: Shell, input: AsyncStream<ShellInput>, onEvent: @Sendable (ShellEvent) async -> Void
    ) async throws {
        let channel = shell.channel
        try await shell.executeThenClose { output, writer in
            try await withThrowingTaskGroup(of: Void.self) { group in
                group.addTask {
                    for await item in input {
                        switch item {
                        case .bytes(let bytes):
                            let data = IOData.byteBuffer(ByteBuffer(bytes: bytes))
                            try await writer.write(SSHChannelData(type: .channel, data: data))
                        case .resize(let size):
                            try await channel.triggerUserOutboundEvent(
                                SSHChannelRequestEvent.WindowChangeRequest(
                                    terminalCharacterWidth: size.columns,
                                    terminalRowHeight: size.rows,
                                    terminalPixelWidth: 0,
                                    terminalPixelHeight: 0
                                )
                            )
                        case .checkAlive:
                            try await channel.triggerUserOutboundEvent(AliveCheck.Start())
                        }
                    }
                }
                for try await chunk in output {
                    guard case .byteBuffer(let buffer) = chunk.data else { continue }
                    await onEvent(.output(Array(buffer.readableBytesView)))
                }
                group.cancelAll()
            }
        }
    }
}
