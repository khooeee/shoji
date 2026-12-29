import CryptoKit

/// How to prove to the server who is connecting.
public enum ShellLogin: Sendable {
    case password(String)
    /// This device's own key, kept in its Secure Enclave.
    case key(SecureEnclave.P256.Signing.PrivateKey)
    /// A key that only serves to pair with a machine.
    case pairingKey(P256.Signing.PrivateKey)

    public enum Method: Sendable {
        case password
        case key
    }

    var method: Method {
        switch self {
        case .password: .password
        case .key, .pairingKey: .key
        }
    }
}
