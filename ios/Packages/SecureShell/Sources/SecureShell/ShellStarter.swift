import NIOCore
import NIOSSH

/// Asks the server for a terminal, then for a login shell in it.
final class ShellStarter: ChannelInboundHandler {
    typealias InboundIn = SSHChannelData

    private let size: TerminalSize
    private var hasTerminal = false
    private var promise: EventLoopPromise<Void>?

    init(size: TerminalSize) {
        self.size = size
    }

    /// Succeeds once the shell runs. Only valid after the handler is in a pipeline.
    var started: EventLoopFuture<Void>? { promise?.futureResult }

    func handlerAdded(context: ChannelHandlerContext) {
        promise = context.eventLoop.makePromise()
    }

    func handlerRemoved(context: ChannelHandlerContext) {
        promise?.fail(ShellProblem.connectionLost)
    }

    func channelActive(context: ChannelHandlerContext) {
        // Without a UTF-8 language, tools such as tmux replace symbols with underscores.
        let language = SSHChannelRequestEvent.EnvironmentRequest(
            wantReply: false, name: "LANG", value: "en_US.UTF-8"
        )
        context.triggerUserOutboundEvent(language, promise: nil)

        let terminal = SSHChannelRequestEvent.PseudoTerminalRequest(
            wantReply: true,
            term: "xterm-256color",
            terminalCharacterWidth: size.columns,
            terminalRowHeight: size.rows,
            terminalPixelWidth: 0,
            terminalPixelHeight: 0,
            terminalModes: SSHTerminalModes([:])
        )
        context.triggerUserOutboundEvent(terminal, promise: nil)
        context.fireChannelActive()
    }

    func userInboundEventTriggered(context: ChannelHandlerContext, event: Any) {
        switch event {
        case is ChannelSuccessEvent where !hasTerminal:
            hasTerminal = true
            context.triggerUserOutboundEvent(
                SSHChannelRequestEvent.ShellRequest(wantReply: true), promise: nil
            )
        case is ChannelSuccessEvent:
            promise?.succeed()
        case is ChannelFailureEvent:
            promise?.fail(ShellProblem.terminalRefused)
        default:
            context.fireUserInboundEventTriggered(event)
        }
    }
}
