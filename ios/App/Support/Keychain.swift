import Foundation
import Security

/// Secrets kept by iOS on this device only. They aren't in backups made for other devices.
struct Keychain {
    let service: String

    func read(_ account: String) throws -> Data? {
        var query = query(account)
        query[kSecReturnData] = true
        var result: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        try check(status)
        return result as? Data
    }

    func write(_ secret: Data, for account: String) throws {
        let values = [kSecValueData: secret] as CFDictionary
        let status = SecItemUpdate(query(account) as CFDictionary, values)
        guard status == errSecItemNotFound else { return try check(status) }

        var item = query(account)
        item[kSecValueData] = secret
        item[kSecAttrAccessible] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        try check(SecItemAdd(item as CFDictionary, nil))
    }

    func delete(_ account: String) throws {
        let status = SecItemDelete(query(account) as CFDictionary)
        if status != errSecItemNotFound { try check(status) }
    }

    private func query(_ account: String) -> [CFString: Any] {
        [kSecClass: kSecClassGenericPassword, kSecAttrService: service, kSecAttrAccount: account]
    }

    private func check(_ status: OSStatus) throws {
        if status != errSecSuccess { throw KeychainError(status: status) }
    }
}
