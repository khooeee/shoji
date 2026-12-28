import NIOCore
import NIOSSH

/// Accepts only the identity the user already trusts. Any other ends the connection before login.
struct ServerIdentityCheck: NIOSSHClientServerAuthenticationDelegate {
    let trusted: ServerIdentity?

    func validateHostKey(hostKey: NIOSSHPublicKey, validationCompletePromise: EventLoopPromise<Void>) {
        let shown = ServerIdentity(hostKey)
        if shown == trusted {
            validationCompletePromise.succeed()
        } else {
            validationCompletePromise.fail(ShellProblem.untrustedServer(shown))
        }
    }
}
