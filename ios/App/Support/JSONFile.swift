import Foundation

/// One value saved as a file in the app's private storage.
struct JSONFile<Value: Codable> {
    private let url: URL

    init(name: String) {
        url = .applicationSupportDirectory.appending(path: "\(name).json")
    }

    func read() -> Value? {
        guard let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(Value.self, from: data)
    }

    func write(_ value: Value) throws {
        try FileManager.default.createDirectory(
            at: url.deletingLastPathComponent(), withIntermediateDirectories: true
        )
        try JSONEncoder().encode(value).write(to: url, options: [.atomic, .completeFileProtection])
    }
}
