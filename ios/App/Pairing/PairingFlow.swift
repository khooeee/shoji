import SecureShell
import UIKit

/// Adds a server in two steps: ask the machine whether it waits to pair, then give it the code it shows.
final class PairingFlow {
    private let navigator: SessionNavigator
    private weak var sheet: UINavigationController?

    init(navigator: SessionNavigator) {
        self.navigator = navigator
    }

    /// The screens to present. They keep the flow alive while they are open.
    func start() -> UIViewController {
        let sheet = UINavigationController(rootViewController: serverStep())
        self.sheet = sheet
        return sheet
    }

    // MARK: Steps

    private func serverStep() -> UIViewController {
        let step = PairingStepViewController(
            title: "Add Server", label: "Server", placeholder: "you@laptop.local",
            help: "On your Linux machine, run npm start in shoji/pair. Then type the server it shows.",
            button: "Next",
            isComplete: { TypedServer($0) != nil },
            submit: { try await self.findMachine($0) },
            alternative: ("Enter by Hand", { self.enterByHand($0) })
        )
        step.field.keyboardType = .emailAddress
        step.field.returnKeyType = .next
        step.navigationItem.leftBarButtonItem = UIBarButtonItem(
            systemItem: .cancel,
            primaryAction: UIAction { [weak step] _ in step?.dismiss(animated: true) }
        )
        return step
    }

    private func codeStep(_ pairing: Pairing) -> UIViewController {
        let step = PairingStepViewController(
            title: "Enter Code", label: "Code", placeholder: "XXXXX-XXXXX",
            help: "Type the code shown on \(pairing.server.host).",
            button: "Pair",
            isComplete: { PairingCode(typed: $0) != nil },
            submit: { try await self.pair(pairing, typedCode: $0) }
        )
        step.field.keyboardType = .asciiCapable
        step.field.autocapitalizationType = .allCharacters
        step.field.returnKeyType = .done
        return step
    }

    // MARK: What the steps do

    private func findMachine(_ typed: String) async throws {
        guard let entry = TypedServer(typed) else { return }
        let pairing = try await explaining(entry.server, entry.username) {
            try await Pairing.begin(with: entry.server, username: entry.username)
        }
        sheet?.pushViewController(codeStep(pairing), animated: true)
    }

    private func pair(_ pairing: Pairing, typedCode: String) async throws {
        guard let code = PairingCode(typed: typedCode) else { return }
        let device = UIDevice.current.userInterfaceIdiom == .pad ? "ipad" : "iphone"
        let deviceKey = try DeviceKey.loadOrCreate().authorizedKey()
        try await explaining(pairing.server, pairing.username) {
            try await pairing.finish(code: code, deviceKey: deviceKey, device: device)
        }
        try navigator.knownServers.trust(pairing.identity, for: pairing.server)
        let host = try save(pairing)
        sheet?.dismiss(animated: true) { [navigator] in navigator.open(host) }
    }

    private func enterByHand(_ typed: String) {
        var host = Host()
        if let entry = TypedServer(typed) {
            host.username = entry.username
            host.address = entry.server.host
            host.port = entry.server.port
        }
        let editor = HostEditorViewController(host: host, hosts: navigator.hosts)
        sheet?.pushViewController(editor, animated: true)
    }

    /// Pairing again with a server that is already on the list only changes how to sign in to it.
    private func save(_ pairing: Pairing) throws -> Host {
        let hosts = navigator.hosts
        var host = hosts.hosts.first { $0.server == pairing.server && $0.username == pairing.username } ?? Host()
        host.address = pairing.server.host
        host.port = pairing.server.port
        host.username = pairing.username
        host.signIn = .key
        try hosts.save(host, password: nil)
        return host
    }

    private func explaining<Result>(
        _ server: ServerAddress, _ username: String, _ work: () async throws -> Result
    ) async throws -> Result {
        do {
            return try await work()
        } catch let problem as PairingProblem {
            throw PairingError(errorDescription: problem.message(for: server, username: username))
        }
    }
}
