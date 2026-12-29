/// What one row of the first screen shows: an open session or a server.
struct HostListRow: Equatable {
    nonisolated enum ID: Hashable {
        case session(ShellSession.ID)
        case host(Host.ID)
    }

    let id: ID
    let title: String
    let subtitle: String
    let symbol: String

    init(_ session: ShellSession) {
        id = .session(session.id)
        title = session.name
        subtitle = session.status
        symbol = session.symbol
    }

    init(_ host: Host) {
        id = .host(host.id)
        title = host.title
        subtitle = host.subtitle
        symbol = "server.rack"
    }
}
