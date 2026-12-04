import Foundation

final class StorePersistence {
    private let userDefaults: UserDefaults
    private let keychain: KeychainStoring
    private let snapshotKey = "aaharnest_store_snapshot_v1"
    private let sessionKeychainAccount = "aaharnest_auth_session_v1"

    init(
        userDefaults: UserDefaults = .standard,
        keychain: KeychainStoring = KeychainService.shared
    ) {
        self.userDefaults = userDefaults
        self.keychain = keychain
    }

    func loadSnapshot() -> PersistedStoreSnapshot {
        var snapshot = PersistedStoreSnapshot()
        if let data = userDefaults.data(forKey: snapshotKey),
           let decoded = try? JSONDecoder().decode(PersistedStoreSnapshot.self, from: data) {
            snapshot = decoded
        }

        // Load auth session from Keychain as canonical secure storage.
        if let sessionData = try? keychain.loadData(account: sessionKeychainAccount),
           let session = try? JSONDecoder().decode(AuthSession.self, from: sessionData) {
            snapshot.session = session
        }

        return snapshot
    }

    func saveSnapshot(_ snapshot: PersistedStoreSnapshot) {
        if let sessionData = try? JSONEncoder().encode(snapshot.session) {
            try? keychain.saveData(sessionData, account: sessionKeychainAccount)
        }

        // Store non-sensitive local commerce state in UserDefaults without duplicating session metadata.
        var localOnly = snapshot
        localOnly.session = AuthSession(
            environment: snapshot.session.environment,
            customBaseURL: snapshot.session.customBaseURL
        )
        if let data = try? JSONEncoder().encode(localOnly) {
            userDefaults.set(data, forKey: snapshotKey)
        }
    }
}
