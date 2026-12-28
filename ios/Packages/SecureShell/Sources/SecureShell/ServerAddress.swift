/// Where a server is reached.
public struct ServerAddress: Hashable, Codable, Sendable, CustomStringConvertible {
    public let host: String
    public let port: Int

    public init(host: String, port: Int) {
        self.host = host.lowercased()
        self.port = port
    }

    public var description: String { "\(host):\(port)" }
}
