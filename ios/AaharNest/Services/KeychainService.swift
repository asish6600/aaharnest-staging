import Foundation
import Security

protocol KeychainStoring: Sendable {
    func saveData(_ data: Data, account: String) throws
    func loadData(account: String) throws -> Data?
    func deleteData(account: String) throws
}

enum KeychainError: LocalizedError {
    case unhandledStatus(OSStatus)

    var errorDescription: String? {
        switch self {
        case .unhandledStatus(let status):
            return "Keychain operation failed with status \(status)."
        }
    }
}

final class KeychainService: KeychainStoring, @unchecked Sendable {
    static let shared = KeychainService()

    private let service: String
    private let lock = NSLock()
    private var entitlementFallbackStore: [String: Data] = [:]

    init(service: String = "\(AppConfig.bundleIdentifier).keychain") {
        self.service = service
    }

    func saveData(_ data: Data, account: String) throws {
        lock.lock()
        defer { lock.unlock() }

        let baseQuery: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]

        let attributesToUpdate: [String: Any] = [
            kSecValueData as String: data
        ]

        let updateStatus = SecItemUpdate(baseQuery as CFDictionary, attributesToUpdate as CFDictionary)
        if updateStatus == errSecSuccess {
            return
        }

        if updateStatus == errSecItemNotFound {
            var addQuery = baseQuery
            addQuery[kSecValueData as String] = data
            addQuery[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            let addStatus = SecItemAdd(addQuery as CFDictionary, nil)
            if addStatus == errSecSuccess {
                return
            }
            if addStatus == errSecMissingEntitlement {
                entitlementFallbackStore[account] = data
                return
            }
            throw KeychainError.unhandledStatus(addStatus)
        }

        if updateStatus == errSecMissingEntitlement {
            entitlementFallbackStore[account] = data
            return
        }

        throw KeychainError.unhandledStatus(updateStatus)
    }

    func loadData(account: String) throws -> Data? {
        lock.lock()
        defer { lock.unlock() }

        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]

        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)

        switch status {
        case errSecSuccess:
            return result as? Data
        case errSecItemNotFound:
            return entitlementFallbackStore[account]
        case errSecMissingEntitlement:
            return entitlementFallbackStore[account]
        default:
            throw KeychainError.unhandledStatus(status)
        }
    }

    func deleteData(account: String) throws {
        lock.lock()
        defer { lock.unlock() }

        entitlementFallbackStore.removeValue(forKey: account)

        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]

        let status = SecItemDelete(query as CFDictionary)
        if status != errSecSuccess && status != errSecItemNotFound && status != errSecMissingEntitlement {
            throw KeychainError.unhandledStatus(status)
        }
    }
}
