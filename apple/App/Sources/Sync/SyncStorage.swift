import Foundation
import Security
import SprossKern

/// Where a signed-in device keeps its account between launches (`SyncAccount`):
/// the token in the Keychain, on this device only and never in iCloud Keychain,
/// the server, the address, the last `SyncMark` and the time of the last sync in UserDefaults.
enum SyncStorage {
    private static let baseUrlKey = "sync.baseUrl"
    private static let emailKey = "sync.email"
    private static let etagKey = "sync.etag"
    private static let digestKey = "sync.digest"
    private static let lastSyncedKey = "sync.lastSynced"
    private static let tokenService = "net.spross.sync"
    private static let tokenAccount = "token"

    /// The account, or nil where any of its three parts is missing —
    /// a reinstall clears UserDefaults and leaves a Keychain token behind.
    static var account: SyncAccount? {
        let defaults = UserDefaults.standard
        guard let baseUrl = defaults.string(forKey: baseUrlKey),
              let email = defaults.string(forKey: emailKey),
              let token = readToken() else { return nil }
        return SyncAccount(baseUrl: baseUrl, email: email, token: token)
    }

    static func keep(_ account: SyncAccount) {
        writeToken(account.token)
        UserDefaults.standard.set(account.baseUrl, forKey: baseUrlKey)
        UserDefaults.standard.set(account.email, forKey: emailKey)
        mark = nil
        lastSynced = nil
    }

    /// Signing out and a revoked token forget all of it; the box stays.
    static func forget() {
        deleteToken()
        for key in [baseUrlKey, emailKey, etagKey, digestKey, lastSyncedKey] {
            UserDefaults.standard.removeObject(forKey: key)
        }
    }

    static var mark: SyncMark? {
        get {
            guard let etag = UserDefaults.standard.string(forKey: etagKey),
                  let digest = UserDefaults.standard.string(forKey: digestKey) else { return nil }
            return SyncMark(etag: etag, digest: digest)
        }
        set {
            UserDefaults.standard.set(newValue?.etag, forKey: etagKey)
            UserDefaults.standard.set(newValue?.digest, forKey: digestKey)
        }
    }

    static var lastSynced: Date? {
        get {
            let millis = UserDefaults.standard.object(forKey: lastSyncedKey) as? Int64
            return millis.map { Date(epochMillis: $0) }
        }
        set { UserDefaults.standard.set(newValue?.epochMillis, forKey: lastSyncedKey) }
    }

    // MARK: Keychain

    private static var tokenQuery: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: tokenService,
         kSecAttrAccount as String: tokenAccount]
    }

    private static func readToken() -> String? {
        var query = tokenQuery
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var found: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &found) == errSecSuccess,
              let data = found as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    private static func writeToken(_ token: String) {
        deleteToken()
        var item = tokenQuery
        item[kSecValueData as String] = Data(token.utf8)
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(item as CFDictionary, nil)
    }

    private static func deleteToken() {
        SecItemDelete(tokenQuery as CFDictionary)
    }
}
