import Network
import NIOCore
import NIOSSH
import dnssd

/// Why a connection didn't open, or ended early.
public enum ShellProblem: Error, Hashable, Sendable {
    /// The server isn't the one the caller trusts. Nothing was sent to sign in.
    case untrustedServer(ServerIdentity)
    case loginRejected(ShellLogin.Method)
    /// The server doesn't take this kind of login at all.
    case loginNotAllowed(ShellLogin.Method)
    case serverNotFound
    case refused
    case noAnswer
    case localNetworkDenied
    /// The server and this library share no encryption or key type.
    case unsupportedServer
    case terminalRefused
    case connectionLost
    case other(String)

    /// Whether trying again soon could work, because the cause is the network and not the server's answer.
    public var mayPass: Bool {
        switch self {
        case .serverNotFound, .refused, .noAnswer, .localNetworkDenied, .connectionLost: true
        default: false
        }
    }

    init(_ error: any Error) {
        switch error {
        case let problem as ShellProblem:
            self = problem
        case let error as NWError:
            self.init(network: error)
        case let error as NIOSSHError:
            self.init(ssh: error)
        case ChannelError.connectTimeout:
            self = .noAnswer
        case is ChannelError:
            self = .connectionLost
        default:
            self = .other(String(describing: error))
        }
    }

    private init(network error: NWError) {
        switch error {
        case .posix(.ECONNREFUSED):
            self = .refused
        case .posix(.ETIMEDOUT), .posix(.EHOSTUNREACH), .posix(.EHOSTDOWN),
            .posix(.ENETUNREACH), .posix(.ENETDOWN):
            self = .noAnswer
        case .posix(.ECONNRESET), .posix(.ECONNABORTED), .posix(.ENOTCONN), .posix(.EPIPE):
            self = .connectionLost
        case .dns(DNSServiceErrorType(kDNSServiceErr_PolicyDenied)):
            self = .localNetworkDenied
        case .dns:
            self = .serverNotFound
        default:
            self = .other(error.localizedDescription)
        }
    }

    private init(ssh error: NIOSSHError) {
        switch error.type {
        case .keyExchangeNegotiationFailure:
            self = .unsupportedServer
        case .channelSetupRejected:
            self = .terminalRefused
        case .tcpShutdown, .creatingChannelAfterClosure:
            self = .connectionLost
        default:
            self = .other(String(describing: error))
        }
    }
}
