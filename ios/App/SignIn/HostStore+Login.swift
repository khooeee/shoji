import SecureShell

extension HostStore {
    func login(for host: Host) throws -> ShellLogin {
        switch host.signIn {
        case .password:
            guard let password = try password(for: host.id) else { throw SignInError.noPassword }
            return .password(password)
        case .key:
            guard let key = try DeviceKey.load() else { throw SignInError.noKey }
            return .key(key)
        }
    }
}
