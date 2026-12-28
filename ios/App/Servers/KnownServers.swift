import SecureShell

/// The identity of each server the user has agreed to trust, one per address and port.
final class KnownServers {
    private let file = JSONFile<[String: ServerIdentity]>(name: "known-servers")
    private var identities: [String: ServerIdentity]

    init() {
        identities = file.read() ?? [:]
    }

    func identity(of server: ServerAddress) -> ServerIdentity? {
        identities[server.description]
    }

    func trust(_ identity: ServerIdentity, for server: ServerAddress) throws {
        identities[server.description] = identity
        try file.write(identities)
    }
}
