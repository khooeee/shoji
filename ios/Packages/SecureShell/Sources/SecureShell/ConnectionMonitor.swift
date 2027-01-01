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
        /// Runs out when the network under an open connection stays away.
        var networkDeadline: Scheduled<Void>?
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

    /// Calls `timeOut()` unless the returned task is cancelled before `duration` passes.
    func scheduleTimeout(after duration: Duration) -> Task<Void, any Error> {
        Task {
            try await Task.sleep(for: duration)
            timeOut()
        }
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

    func userInboundEventTriggered(context: ChannelHandlerContext, event: Any) {
        switch event {
        case let event as NIOTSNetworkEvents.WaitingForConnectivity:
            wait(for: event.transientError)
        case let event as NIOTSNetworkEvents.ViabilityUpdate where context.channel.isActive:
            networkChanged(isUsable: event.isViable, on: context.eventLoop)
        default:
            context.fireUserInboundEventTriggered(event)
        }
    }

    /// Apple's network stack keeps trying while a connection can't be made yet. That gives the user
    /// time to answer the local network question, but some answers are already final.
    private func wait(for error: NWError) {
        switch error {
        case .posix(.ECONNREFUSED),
            .dns(DNSServiceErrorType(kDNSServiceErr_NoSuchRecord)),
            .dns(DNSServiceErrorType(kDNSServiceErr_NoSuchName)):
            fail(ShellProblem(error))
        default:
            state.withLock { $0.delay = ShellProblem(error) }
        }
    }

    /// A connection can't move from Wi-Fi to mobile data. If its network doesn't come back, it is lost.
    private func networkChanged(isUsable: Bool, on eventLoop: any EventLoop) {
        let deadline = isUsable ? nil : eventLoop.scheduleTask(in: .seconds(5)) { self.fail(.connectionLost) }
        let previous = state.withLock { state in
            defer { state.networkDeadline = deadline }
            return state.networkDeadline
        }
        previous?.cancel()
    }
}
