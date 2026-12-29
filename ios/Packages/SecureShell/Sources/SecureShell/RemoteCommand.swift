import NIOCore

/// Signs in to a server, runs one command without a terminal, and gives what it prints.
struct RemoteCommand: Sendable {
    let connection: SecureConnection

    /// Throws a `ShellProblem`, or `CancellationError` when cancelled.
    @concurrent
    func output(of command: String) async throws -> String {
        let monitor = ConnectionMonitor()
        let deadline = Task {
            try await Task.sleep(for: .seconds(30))
            monitor.timeOut()
        }
        defer {
            deadline.cancel()
            monitor.close()
        }
        do {
            return try await withTaskCancellationHandler {
                let session = try await connection.open(.command(command), monitor: monitor)
                let output = try await read(session)
                if let problem = monitor.problem { throw problem }
                return output
            } onCancel: {
                monitor.close()
            }
        } catch {
            try Task.checkCancellation()
            throw monitor.problem ?? ShellProblem(error)
        }
    }

    private func read(_ session: SecureConnection.Session) async throws -> String {
        try await session.executeThenClose { output, _ in
            var bytes: [UInt8] = []
            for try await chunk in output {
                guard chunk.type == .channel, case .byteBuffer(let buffer) = chunk.data else { continue }
                bytes += buffer.readableBytesView
                // Shoji may not trust this server yet, so it doesn't get to fill the memory.
                guard bytes.count <= 65_536 else { throw ShellProblem.connectionLost }
            }
            return String(decoding: bytes, as: UTF8.self)
        }
    }
}
