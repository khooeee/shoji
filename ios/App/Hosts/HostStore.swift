import Foundation
import Observation

/// The user's servers and their passwords.
@Observable
final class HostStore {
    private(set) var hosts: [Host]

    @ObservationIgnored private let file = JSONFile<[Host]>(name: "hosts")
    @ObservationIgnored private let passwords = Keychain(service: "com.khooeee.shoji.passwords")

    init() {
        hosts = file.read() ?? []
        forgetUnusedPasswords()
    }

    func host(_ id: Host.ID) -> Host? {
        hosts.first { $0.id == id }
    }

    /// Adds or updates a host. A `nil` password keeps the saved one, unless the host now signs in with the key.
    func save(_ host: Host, password: String?) throws {
        if let password { try passwords.write(Data(password.utf8), for: host.id.uuidString) }
        var updated = hosts
        if let index = updated.firstIndex(where: { $0.id == host.id }) {
            updated[index] = host
        } else {
            updated.append(host)
        }
        try file.write(updated)
        hosts = updated
        forgetUnusedPasswords()
    }

    func delete(_ id: Host.ID) throws {
        try passwords.delete(id.uuidString)
        let remaining = hosts.filter { $0.id != id }
        try file.write(remaining)
        hosts = remaining
    }

    func password(for id: Host.ID) throws -> String? {
        try passwords.read(id.uuidString).map { String(decoding: $0, as: UTF8.self) }
    }

    /// A host that signs in with the key has no use for the password it had before. One that can't be deleted
    /// now goes the next time.
    private func forgetUnusedPasswords() {
        for host in hosts where host.signIn == .key {
            try? passwords.delete(host.id.uuidString)
        }
    }
}
