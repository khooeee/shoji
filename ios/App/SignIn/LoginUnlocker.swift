import Foundation
import SecureShell

/// Gets what a host needs to sign in: its saved password, or this device's key once the user unlocks it.
struct LoginUnlocker {
    let hosts: HostStore

    func login(for host: Host) async throws -> ShellLogin {
        switch host.signIn {
        case .password:
            guard let password = try hosts.password(for: host.id) else { throw SignInError.noPassword }
            return .password(password)
        case .key:
            guard let key = try DeviceKey.load() else { throw SignInError.noKey }
            return .key(try await key.unlock(reason: "Sign in to \(host.title)"))
        }
    }
}
