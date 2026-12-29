import Foundation
import Observation

/// How large terminal text is. All sessions share it, and it is kept between launches.
@Observable
final class TextSize {
    private(set) var points: Int

    @ObservationIgnored private let key = "terminalTextSize"

    init() {
        points = Self.allowed(UserDefaults.standard.object(forKey: key) as? Int ?? 13)
    }

    func set(_ points: Int) {
        let points = Self.allowed(points)
        guard points != self.points else { return }
        self.points = points
        UserDefaults.standard.set(points, forKey: key)
    }

    private static func allowed(_ points: Int) -> Int { min(max(points, 6), 48) }
}
