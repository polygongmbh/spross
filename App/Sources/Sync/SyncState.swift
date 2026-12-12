import Foundation
import Observation
import SprossKern

/// What the Sync section shows (`SyncRow`): the account this device is signed in with,
/// a sign-in waiting for its mailed code, whether a sync runs, when the last one did,
/// and the line a sync's error leaves. The operations are `AppModel+Sync`.
@MainActor
@Observable
final class SyncState {
    /// Nil while signed out; a device that never signed in makes no request at all.
    private(set) var account: SyncAccount? = SyncStorage.account
    /// The address a code went to, while the code is awaited — memory only.
    var pendingEmail: String?
    private(set) var running = false
    private(set) var lastSynced: Date? = SyncStorage.lastSynced
    /// The line under the status: a sync's error while signed in,
    /// or why the device was signed out until the learner acts.
    var error: SyncError?

    // why: ignored by Observation — one transport for every request, never drawn.
    @ObservationIgnored let transport = URLSessionSyncTransport()

    var mark: SyncMark? { SyncStorage.mark }

    func signedIn(_ account: SyncAccount) {
        SyncStorage.keep(account)
        self.account = account
        pendingEmail = nil
        lastSynced = nil
        error = nil
    }

    func forget() {
        SyncStorage.forget()
        account = nil
        lastSynced = nil
    }

    func synced(_ mark: SyncMark) {
        let now = Date()
        SyncStorage.mark = mark
        SyncStorage.lastSynced = now
        lastSynced = now
        error = nil
    }

    /// Claims the one sync that may run; false while another does.
    func begin() -> Bool {
        guard !running else { return false }
        running = true
        return true
    }

    func end() { running = false }
}
