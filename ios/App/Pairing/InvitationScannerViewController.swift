import UIKit
import VisionKit

/// Shows the camera until it sees the QR code of a machine that waits to pair.
final class InvitationScannerViewController: UIViewController {
    private let onScan: (ScannedInvitation) -> Void
    private let camera = DataScannerViewController(
        recognizedDataTypes: [.barcode(symbologies: [.qr])],
        isHighFrameRateTrackingEnabled: false,
        isHighlightingEnabled: true
    )
    private var isDone = false

    init(onScan: @escaping (ScannedInvitation) -> Void) {
        self.onScan = onScan
        super.init(nibName: nil, bundle: nil)
        title = "Scan QR Code"
        navigationItem.subtitle = "npm start shows it"
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        camera.delegate = self
        addChild(camera)
        camera.view.frame = view.bounds
        camera.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(camera.view)
        camera.didMove(toParent: self)
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        do {
            try camera.startScanning()
        } catch {
            show(error, title: "Couldn’t Use the Camera")
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        camera.stopScanning()
    }

    private func read(_ items: [RecognizedItem]) {
        for case .barcode(let barcode) in items {
            guard !isDone, let text = barcode.payloadStringValue else { continue }
            guard let invitation = ScannedInvitation(text) else {
                navigationItem.subtitle = "That isn’t the code from npm start"
                continue
            }
            isDone = true
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            onScan(invitation)
        }
    }
}

extension InvitationScannerViewController: DataScannerViewControllerDelegate {
    func dataScanner(
        _ dataScanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]
    ) {
        read(addedItems)
    }

    /// The text of a code can come a moment after the code itself.
    func dataScanner(
        _ dataScanner: DataScannerViewController, didUpdate updatedItems: [RecognizedItem],
        allItems: [RecognizedItem]
    ) {
        read(updatedItems)
    }
}
