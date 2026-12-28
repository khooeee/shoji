import SecureShell
import UIKit

/// Asks about a server seen for the first time, or warns that a known one has changed.
struct ServerTrustAlert {
    let server: ServerAddress
    let shown: ServerIdentity
    let saved: ServerIdentity?

    /// Returns whether the user trusts the server.
    func ask(from presenter: UIViewController) async -> Bool {
        await withCheckedContinuation { answer in
            let alert = UIAlertController(title: title, message: message, preferredStyle: .alert)
            let trust = UIAlertAction(
                title: saved == nil ? "Trust and Connect" : "Trust New Identity",
                style: saved == nil ? .default : .destructive
            ) { _ in answer.resume(returning: true) }
            let refuse = UIAlertAction(title: saved == nil ? "Cancel" : "Don’t Connect", style: .cancel) { _ in
                answer.resume(returning: false)
            }
            alert.addAction(trust)
            alert.addAction(refuse)
            // Trusting a new server is normal. Trusting a changed one isn't.
            alert.preferredAction = saved == nil ? trust : refuse
            presenter.present(alert, animated: true)
        }
    }

    private var title: String {
        saved == nil ? "New Server" : "Warning: Server Changed"
    }

    private var message: String {
        guard let saved else {
            return """
                This is the first time Shoji connects to \(server). \
                Check that this is your server’s fingerprint.

                \(shown.algorithm)
                \(shown.fingerprint)
                """
        }
        return """
            \(server) has a different identity than last time. It may have been reinstalled, \
            or someone may be posing as it. Shoji hasn’t signed in.

            Last time: \(saved.algorithm)
            \(saved.fingerprint)

            Now: \(shown.algorithm)
            \(shown.fingerprint)
            """
    }
}
