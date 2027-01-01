import Foundation
import SecureShell

/// A server the user has added. Its password is in the Keychain, never here.
nonisolated struct Host: Codable, Hashable, Identifiable {
    /// Ready-made start commands to choose from.
    static let suggestedStartCommands = ["tmux new -As session"]

    enum SignIn: String, Codable {
        case password
        case key
    }

    var id = UUID()
    var name = ""
    var address = ""
    var port = ServerAddress.defaultPort
    var username = ""
    var signIn = SignIn.password
    /// Typed into the shell each time it opens. Optional so that hosts saved without it still load.
    var startCommand: String?

    var title: String { name.isEmpty ? address : name }

    var subtitle: String {
        port == ServerAddress.defaultPort ? "\(username)@\(address)" : "\(username)@\(address):\(port)"
    }

    var server: ServerAddress { ServerAddress(host: address, port: port) }
}
