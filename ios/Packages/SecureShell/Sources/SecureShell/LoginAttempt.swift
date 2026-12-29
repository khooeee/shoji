import NIOCore
import NIOSSH

/// Offers the login once. If the server asks again, it said no, and this works out why.
final class LoginAttempt: NIOSSHClientUserAuthenticationDelegate {
    private let username: String
    private let login: ShellLogin
    private var offered = false

    init(username: String, login: ShellLogin) {
        self.username = username
        self.login = login
    }

    func nextAuthenticationType(
        availableMethods: NIOSSHAvailableUserAuthenticationMethods,
        nextChallengePromise: EventLoopPromise<NIOSSHUserAuthenticationOffer?>
    ) {
        guard !offered else {
            let allowed = availableMethods.contains(login.method == .password ? .password : .publicKey)
            nextChallengePromise.fail(
                allowed ? ShellProblem.loginRejected(login.method) : .loginNotAllowed(login.method)
            )
            return
        }
        offered = true
        nextChallengePromise.succeed(.init(username: username, serviceName: "", offer: offer))
    }

    private var offer: NIOSSHUserAuthenticationOffer.Offer {
        switch login {
        case .password(let password):
            .password(.init(password: password))
        case .key(let key):
            .privateKey(.init(privateKey: NIOSSHPrivateKey(secureEnclaveP256Key: key)))
        case .pairingKey(let key):
            .privateKey(.init(privateKey: NIOSSHPrivateKey(p256Key: key)))
        }
    }
}
