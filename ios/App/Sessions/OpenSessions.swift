import Observation

/// The sessions that are open now, oldest first. They keep running while they are off screen.
@Observable
final class OpenSessions {
    private(set) var all: [ShellSession] = []
    @ObservationIgnored var onClose: (ShellSession) -> Void = { _ in }

    @ObservationIgnored private let hosts: HostStore
    @ObservationIgnored private let knownServers: KnownServers

    init(hosts: HostStore, knownServers: KnownServers) {
        self.hosts = hosts
        self.knownServers = knownServers
    }

    func open(_ host: Host) -> ShellSession {
        let session = ShellSession(
            host: host, name: unusedName(like: host.title), hosts: hosts, knownServers: knownServers
        )
        session.onEnd = { [weak self, weak session] in
            if let session { self?.close(session) }
        }
        all.append(session)
        return session
    }

    func close(_ session: ShellSession) {
        guard let index = all.firstIndex(where: { $0 === session }) else { return }
        all.remove(at: index)
        session.disconnect()
        onClose(session)
    }

    /// Call this when the user returns to the app.
    func resume() {
        for session in all { session.resume() }
    }

    /// The session that many places further on, going around at the ends.
    func neighbor(of session: ShellSession, offset: Int) -> ShellSession? {
        guard let index = all.firstIndex(where: { $0 === session }) else { return nil }
        return all[(index + offset + all.count) % all.count]
    }

    private func unusedName(like name: String) -> String {
        let taken = Set(all.map { $0.name.lowercased() })
        var candidate = name
        var number = 2
        while taken.contains(candidate.lowercased()) {
            candidate = "\(name) \(number)"
            number += 1
        }
        return candidate
    }
}
