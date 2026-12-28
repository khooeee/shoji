import CryptoKit

/// How to prove to the server who is connecting.
public enum ShellLogin: Sendable {
    case password(String)
    case key(SecureEnclave.P256.Signing.PrivateKey)

    public enum Method: Sendable {
        case password
        case key
    }

    var method: Method {
        switch self {
        case .password: .password
        case .key: .key
        }
    }
}
