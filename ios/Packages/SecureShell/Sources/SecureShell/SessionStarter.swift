import NIOCore
import NIOSSH

/// Asks the server for a login shell in a terminal, or to run one command without a terminal.
final class SessionStarter: ChannelInboundHandler {
    typealias InboundIn = SSHChannelData

    enum Purpose: Sendable {
        case shell(TerminalSize)
        case command(String)
    }

    /// What is still to be asked. Each request waits until the server agrees to the one before.
    private var requests: ArraySlice<any Sendable>
    private var promise: EventLoopPromise<Void>?

    init(_ purpose: Purpose) {
        switch purpose {
        case .shell(let size):
            let terminal = SSHChannelRequestEvent.PseudoTerminalRequest(
                wantReply: true,
                term: "xterm-256color",
                terminalCharacterWidth: size.columns,
                terminalRowHeight: size.rows,
                terminalPixelWidth: 0,
                terminalPixelHeight: 0,
                terminalModes: SSHTerminalModes([:])
            )
            requests = [terminal, SSHChannelRequestEvent.ShellRequest(wantReply: true)]
        case .command(let command):
            requests = [SSHChannelRequestEvent.ExecRequest(command: command, wantReply: true)]
        }
    }

    /// Succeeds once the shell or the command runs. Only valid after the handler is in a pipeline.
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
        askNext(context)
        context.fireChannelActive()
    }

    func userInboundEventTriggered(context: ChannelHandlerContext, event: Any) {
        switch event {
        case is ChannelSuccessEvent:
            askNext(context)
        case is ChannelFailureEvent:
            promise?.fail(ShellProblem.terminalRefused)
        default:
            context.fireUserInboundEventTriggered(event)
        }
    }

    private func askNext(_ context: ChannelHandlerContext) {
        if let request = requests.popFirst() {
            context.triggerUserOutboundEvent(request, promise: nil)
        } else {
            promise?.succeed()
        }
    }
}
