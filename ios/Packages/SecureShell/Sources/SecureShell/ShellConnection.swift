import NIOCore
import NIOSSH

/// One SSH connection to one server, running a login shell in a terminal.
public struct ShellConnection: Sendable {
    private let connection: SecureConnection

    /// - Parameter trusted: The only identity to accept. With any other, or with `nil`, `run` throws
    ///   `ShellProblem.untrustedServer` before signing in.
    public init(server: ServerAddress, username: String, login: ShellLogin, trusted: ServerIdentity?) {
        connection = SecureConnection(server: server, username: username, login: login, trusted: trusted)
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
                let shell = try await connection.open(.shell(size), monitor: monitor)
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

    private func exchange(
        with shell: SecureConnection.Session, input: AsyncStream<ShellInput>, onEvent: @Sendable (ShellEvent) async -> Void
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
