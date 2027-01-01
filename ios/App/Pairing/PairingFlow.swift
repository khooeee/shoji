import AVFoundation
import SecureShell
import UIKit
import VisionKit

/// Adds a server in two steps: ask the machine whether it waits to pair, then give it the code it shows.
/// Scanning the machine's QR code or hearing its pairing sound does both.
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
        let canScan = DataScannerViewController.isSupported
        var choices: [PairingStepViewController.Choice] = []
        if canScan { choices.append(("Scan QR Code", "qrcode.viewfinder", { _ in self.scan() })) }
        choices.append(("Pair by Sound", "waveform", { _ in self.listen() }))
        let how = canScan
            ? "scan the QR code, pair by sound, or type the server it shows."
            : "pair by sound or type the server it shows."

        let step = PairingStepViewController(
            title: "Add Server", label: "Server", placeholder: "you@laptop.local",
            help: "On your Linux machine, run npm start in shoji/pair. Then \(how)",
            button: "Next",
            isComplete: { TypedServer($0) != nil },
            submit: { try await self.findMachine($0) },
            above: choices,
            below: ("Enter by Hand", nil, { self.enterByHand($0) })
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
            submit: { typed in
                guard let code = PairingCode(typed: typed) else { return }
                try await self.pair(pairing, code: code)
            }
        )
        step.field.keyboardType = .asciiCapable
        step.field.autocapitalizationType = .allCharacters
        step.field.returnKeyType = .done
        return step
    }

    /// For a machine that doesn't know the address it is reached by, such as one in the cloud.
    private func addressStep(_ invitation: ScannedInvitation) -> UIViewController {
        let step = PairingStepViewController(
            title: "Enter Server", label: "Server", placeholder: "\(invitation.username)@example.com",
            help: "Shoji has the code, but can’t find the machine from here. Type the address you use to "
                + "reach it.",
            button: "Pair",
            isComplete: { TypedServer($0) != nil },
            submit: { typed in
                guard let entry = TypedServer(typed, defaultPort: invitation.port) else { return }
                try await self.pair(self.begin(with: entry), code: invitation.code)
            }
        )
        step.field.text = "\(invitation.username)@"
        step.field.keyboardType = .emailAddress
        step.field.returnKeyType = .done
        return step
    }

    // MARK: What the steps do

    private func findMachine(_ typed: String) async throws {
        guard let entry = TypedServer(typed) else { return }
        let pairing = try await begin(with: entry)
        sheet?.pushViewController(codeStep(pairing), animated: true)
    }

    private func begin(with entry: TypedServer) async throws -> Pairing {
        try await explaining(entry.server, entry.username) {
            try await Pairing.begin(with: entry.server, username: entry.username)
        }
    }

    private func scan() {
        guard let step = sheet?.topViewController as? PairingStepViewController else { return }
        step.run {
            guard await AVCaptureDevice.requestAccess(for: .video), DataScannerViewController.isAvailable else {
                throw PairingError(
                    errorDescription: "Shoji isn’t allowed to use the camera. Turn it on under Settings > "
                        + "Privacy & Security > Camera, or type the server."
                )
            }
            self.sheet?.pushViewController(self.scanner(returningTo: step), animated: true)
        }
    }

    /// Shows the camera, and goes back to the first step to pair with what it saw.
    private func scanner(returningTo step: PairingStepViewController) -> UIViewController {
        InvitationScannerViewController { [weak self, weak step] invitation in
            // The next screen may follow right away, and two animations would get in each other's way.
            self?.sheet?.popViewController(animated: false)
            step?.field.text = invitation.bestServer
            step?.run { try await self?.pair(with: invitation) }
        }
    }

    private func listen() {
        guard let step = sheet?.topViewController as? PairingStepViewController else { return }
        step.run {
            guard await AVAudioApplication.requestRecordPermission() else {
                throw PairingError(
                    errorDescription: "Shoji isn’t allowed to use the microphone. Turn it on under Settings > "
                        + "Privacy & Security > Microphone, or type the server."
                )
            }
            self.sheet?.pushViewController(self.listener(returningTo: step), animated: true)
        }
    }

    /// Listens for the pairing sound, and goes back to the first step to pair with what it heard.
    private func listener(returningTo step: PairingStepViewController) -> UIViewController {
        InvitationListenerViewController { [weak self, weak step] invitation in
            // The next screen may follow right away, and two animations would get in each other's way.
            self?.sheet?.popViewController(animated: false)
            step?.field.text = invitation.bestServer
            step?.run { try await self?.pair(with: invitation) }
        }
    }

    private func pair(with invitation: ScannedInvitation) async throws {
        let username = invitation.username
        switch try await MachineSearch(servers: invitation.servers, username: username).run() {
        case .ready(let pairing):
            try await pair(pairing, code: invitation.code)
        case .notFound:
            sheet?.pushViewController(addressStep(invitation), animated: true)
        case .failed(let problem, let server):
            throw PairingError(errorDescription: problem.message(for: server, username: username))
        }
    }

    private func pair(_ pairing: Pairing, code: PairingCode) async throws {
        let device = UIDevice.current.userInterfaceIdiom == .pad ? "ipad" : "iphone"
        let deviceKey = try DeviceKey.authorizedKey()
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
