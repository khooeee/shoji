import Network
import NIOCore
import NIOTransportServices
import Synchronization
import dnssd

/// Keeps the first thing that goes wrong with a connection, and closes it.
///
/// Later errors only say that the connection is closed, so the first one is the reason.
final class ConnectionMonitor: ChannelInboundHandler, Sendable {
    typealias InboundIn = Any

    private struct State {
        var channel: (any Channel)?
        var problem: ShellProblem?
        /// Why the connection can't be made yet. It may still work out.
        var delay: ShellProblem?
        var isClosed = false
    }

    private let state = Mutex(State())

    var problem: ShellProblem? { state.withLock(\.problem) }

    func fail(_ problem: ShellProblem) {
        state.withLock { $0.problem = $0.problem ?? problem }
        close()
    }

    /// Gives up on a connection that has taken too long.
    func timeOut() {
        fail(state.withLock(\.delay) ?? .noAnswer)
    }

    func close() {
        let channel = state.withLock { state in
            state.isClosed = true
            return state.channel
        }
        channel?.close(promise: nil)
    }

    func handlerAdded(context: ChannelHandlerContext) {
        let isClosed = state.withLock { state in
            state.channel = context.channel
            return state.isClosed
        }
        if isClosed { context.close(promise: nil) }
    }

    func errorCaught(context: ChannelHandlerContext, error: any Error) {
        fail(ShellProblem(error))
    }

    /// Apple's network stack keeps trying while a connection can't be made yet. That gives the user
    /// time to answer the local network question, but some answers are already final.
    func userInboundEventTriggered(context: ChannelHandlerContext, event: Any) {
        guard let waiting = event as? NIOTSNetworkEvents.WaitingForConnectivity else {
            context.fireUserInboundEventTriggered(event)
            return
        }
        switch waiting.transientError {
        case .posix(.ECONNREFUSED),
            .dns(DNSServiceErrorType(kDNSServiceErr_NoSuchRecord)),
            .dns(DNSServiceErrorType(kDNSServiceErr_NoSuchName)):
            fail(ShellProblem(waiting.transientError))
        default:
            state.withLock { $0.delay = ShellProblem(waiting.transientError) }
        }
    }
}
