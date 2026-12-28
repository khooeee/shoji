import NIOCore
import NIOSSH

/// Finds out whether a quiet connection still works, by asking the server something it has to answer.
final class AliveCheck: ChannelDuplexHandler {
    typealias InboundIn = SSHChannelData
    typealias InboundOut = SSHChannelData
    typealias OutboundIn = SSHChannelData
    typealias OutboundOut = SSHChannelData

    /// Send this event through the shell's channel to start a check.
    struct Start: Sendable {}

    private let monitor: ConnectionMonitor
    private var deadline: Scheduled<Void>?

    init(monitor: ConnectionMonitor) {
        self.monitor = monitor
    }

    func triggerUserOutboundEvent(
        context: ChannelHandlerContext, event: Any, promise: EventLoopPromise<Void>?
    ) {
        guard event is Start else {
            context.triggerUserOutboundEvent(event, promise: promise)
            return
        }
        promise?.succeed()
        guard deadline == nil else { return }
        // Servers don't take variables once a shell runs, but SSH makes them say so.
        let question = SSHChannelRequestEvent.EnvironmentRequest(
            wantReply: true, name: "SHOJI_ALIVE", value: "1"
        )
        context.triggerUserOutboundEvent(question, promise: nil)
        waitForAnswer(context)
    }

    // The answer comes after any output that was already on its way.
    func channelRead(context: ChannelHandlerContext, data: NIOAny) {
        if deadline != nil { waitForAnswer(context) }
        context.fireChannelRead(data)
    }

    func userInboundEventTriggered(context: ChannelHandlerContext, event: Any) {
        guard deadline != nil, event is ChannelSuccessEvent || event is ChannelFailureEvent else {
            context.fireUserInboundEventTriggered(event)
            return
        }
        stopWaiting()
    }

    func handlerRemoved(context: ChannelHandlerContext) {
        stopWaiting()
    }

    private func waitForAnswer(_ context: ChannelHandlerContext) {
        deadline?.cancel()
        deadline = context.eventLoop.scheduleTask(in: .seconds(5)) { [monitor] in
            monitor.fail(.connectionLost)
        }
    }

    private func stopWaiting() {
        deadline?.cancel()
        deadline = nil
    }
}
