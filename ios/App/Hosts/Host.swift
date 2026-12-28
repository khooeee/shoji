import Foundation
import SecureShell

/// A server the user has added. Its password is in the Keychain, never here.
nonisolated struct Host: Codable, Hashable, Identifiable {
    enum SignIn: String, Codable {
        case password
        case key
    }

    var id = UUID()
    var name = ""
    var address = ""
    var port = 22
    var username = ""
    var signIn = SignIn.password

    var title: String { name.isEmpty ? address : name }

    var subtitle: String {
        port == 22 ? "\(username)@\(address)" : "\(username)@\(address):\(port)"
    }

    var server: ServerAddress { ServerAddress(host: address, port: port) }
}
