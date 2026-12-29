import UIKit

/// Lets the user pinch a terminal to change the text size.
final class TextSizePinch: UIPinchGestureRecognizer, UIGestureRecognizerDelegate {
    private let textSize: TextSize
    private var startPoints = 0

    init(_ textSize: TextSize) {
        self.textSize = textSize
        super.init(target: nil, action: nil)
        addTarget(self, action: #selector(pinched))
        delegate = self
    }

    // Whole points only, because the shell has to redraw for every new size.
    @objc private func pinched() {
        switch state {
        case .began:
            startPoints = textSize.points
            cancelDrags()
        case .changed:
            textSize.set(Int((CGFloat(startPoints) * scale).rounded()))
        default:
            break
        }
    }

    /// Two fingers rarely land together, so the first one may already be scrolling.
    func gestureRecognizer(
        _ recognizer: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer
    ) -> Bool {
        other.view === view && other is UIPanGestureRecognizer
    }

    private func cancelDrags() {
        for case let drag as UIPanGestureRecognizer in view?.gestureRecognizers ?? []
        where drag.state == .began || drag.state == .changed {
            drag.isEnabled = false
            drag.isEnabled = true
        }
    }
}
