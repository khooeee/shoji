/// Looks for a machine that waits to pair, at all the addresses it may have.
public struct MachineSearch: Sendable {
    public enum Outcome: Sendable {
        case ready(Pairing)
        /// No address leads anywhere from this network.
        case notFound
        /// An address leads somewhere, but pairing can't go on there.
        case failed(PairingProblem, at: ServerAddress)
    }

    private enum Event {
        case answer(rank: Int, Result<Pairing, PairingProblem>)
        case waitedEnough
        case cancelled
    }

    /// Best first.
    private let servers: [ServerAddress]
    private let username: String

    public init(servers: [ServerAddress], username: String) {
        self.servers = servers
        self.username = username
    }

    /// Asks at all addresses at once. When one is ready, the better ones get a little longer, because
    /// Shoji keeps using the address it picks here. When one leads to a machine that can't pair, that may
    /// be another machine, so the rest get longer still. Throws only `CancellationError`.
    public func run() async throws -> Outcome {
        let outcome = await withTaskGroup(of: Event.self) { group -> Outcome in
            for rank in servers.indices {
                group.addTask { await ask(rank) }
            }
            defer { group.cancelAll() }

            var ready: [Int: Pairing] = [:]
            var problems: [Int: PairingProblem] = [:]
            search: for await event in group {
                switch event {
                case .answer(let rank, .success(let pairing)):
                    if ready.isEmpty { group.addTask { await wait(for: .seconds(2)) } }
                    ready[rank] = pairing
                case .answer(let rank, .failure(let problem)):
                    if !problem.isUnreachable, problems.values.allSatisfy(\.isUnreachable) {
                        group.addTask { await wait(for: .seconds(5)) }
                    }
                    problems[rank] = problem
                case .waitedEnough:
                    break search
                case .cancelled:
                    continue
                }
                // Nothing better can come once every address, or every one before the best, has failed.
                if (0..<(ready.keys.min() ?? servers.count)).allSatisfy({ problems[$0] != nil }) { break }
            }

            if let best = ready.min(by: { $0.key < $1.key }) { return .ready(best.value) }
            let telling = problems.filter { !$0.value.isUnreachable }.min { $0.key < $1.key }
            return telling.map { .failed($0.value, at: servers[$0.key]) } ?? .notFound
        }
        try Task.checkCancellation()
        return outcome
    }

    private func ask(_ rank: Int) async -> Event {
        do {
            return .answer(rank: rank, .success(try await Pairing.begin(with: servers[rank], username: username)))
        } catch let problem as PairingProblem {
            return .answer(rank: rank, .failure(problem))
        } catch {
            return .cancelled
        }
    }

    private func wait(for time: Duration) async -> Event {
        do {
            try await Task.sleep(for: time)
            return .waitedEnough
        } catch {
            return .cancelled
        }
    }
}

extension PairingProblem {
    /// Whether nothing answered, so that another address may still lead to the machine.
    fileprivate var isUnreachable: Bool {
        switch self {
        case .connection(.serverNotFound), .connection(.refused), .connection(.noAnswer): true
        default: false
        }
    }
}
