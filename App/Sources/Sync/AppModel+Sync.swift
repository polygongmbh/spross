import Foundation
import SprossKern
import UIKit

/// What set a sync off. The foreground can come back to a drill, the listening run or a session,
/// so it looks before it asks the server; the learner's own tap comes from Settings, where none can be.
enum SyncTrigger {
    case foreground, sessionEnd, learner
}

/// Signing in, a sync and the account's other dealings, each kern's call (`SyncSignIn`, `SyncClient`)
/// run off the main thread; the state they leave is `SyncState`, the screen `SyncRow` (`docs/sync.md`).
extension AppModel {

    // MARK: Signing in

    /// Mails a code to `email` (already `SyncInput.email`), written in the chrome language;
    /// nil once the server took it, and the section then waits for the code.
    func requestSyncCode(_ email: String) async -> SyncError? {
        guard let baseUrl = SyncProtocol.shared.DEFAULT_BASE_URL else { return nil }
        let transport = sync.transport
        let language = LanguageChoices.shared.chromeLanguage(source: sourceLanguage)
        let error = await Task.detached {
            SyncSignIn(transport: transport, baseUrl: baseUrl)
                .requestCode(email: email, language: language)
        }.value
        if error == nil { sync.pendingEmail = email }
        return error
    }

    /// The mailed code (already `SyncInput.code`) for the address it went to.
    func verifySyncCode(_ code: String) async -> SyncError? {
        guard let email = sync.pendingEmail, let baseUrl = SyncProtocol.shared.DEFAULT_BASE_URL else { return nil }
        let transport = sync.transport
        let outcome = await Task.detached {
            SyncSignIn(transport: transport, baseUrl: baseUrl)
                .verify(email: email, code: code)
        }.value
        return signedIn(outcome)
    }

    /// Another device's code, scanned or typed, on the server it names.
    func redeemSyncLink(_ link: LinkInput) async -> SyncError? {
        let transport = sync.transport
        let outcome = await Task.detached { SyncSignIn.companion.redeem(link: link, transport: transport) }.value
        return signedIn(outcome)
    }

    private func signedIn(_ outcome: SignInOutcome) -> SyncError? {
        switch onEnum(of: outcome) {
        case .failed(let failed):
            return failed.error
        case .signedIn(let signedIn):
            sync.signedIn(signedIn.account)
            Task { await runSync(.learner) }
            return nil
        }
    }

    // MARK: A sync

    /// One sync of every stored box, skipped while signed out, while another runs,
    /// and while a session, a drill or the story is on screen.
    /// What comes back to merge goes through the import path (`restore`), which re-opens the box
    /// where the learner stands.
    func runSync(_ trigger: SyncTrigger) async {
        guard let account = sync.account, phase == .ready, !sessionPresented, let box else { return }
        if trigger == .foreground, screenCovered { return }
        guard sync.begin() else { return }
        defer { sync.end() }

        // why: an answer still waiting to be written belongs in what goes up.
        try? await store.saveNow(state: box, scope: BoxChange.stamped.saveScope)
        let local = await store.storedBoxes()
        let mark = sync.mark
        let transport = sync.transport
        let outcome = await Task.detached {
            SyncClient(account: account, transport: transport).sync(local: local, mark: mark)
        }.value
        // why: signed out, or in again, while it ran — the answer is an account's no longer here.
        guard sync.account?.token == account.token else { return }

        switch onEnum(of: outcome) {
        case .synced(let synced):
            if let merged = synced.merged {
                // why: something came up over the tabs while it ran. The mark is dropped with the result,
                // so the next sync reads the server's version again rather than pushing over it.
                guard phase == .ready, !sessionPresented, trigger == .learner || !screenCovered else { return }
                do { try await restore(merged) } catch { return }
            }
            sync.synced(synced.mark)
        case .failed(let failed):
            report(failed.error, waiting: trigger == .learner)
        }
    }

    // MARK: The account

    /// The code another device signs in with, or nil with the error on the section's line.
    func syncLinkCode() async -> SyncLinkedCode? {
        guard let account = sync.account else { return nil }
        let transport = sync.transport
        let outcome = await Task.detached { SyncClient(account: account, transport: transport).linkCode() }.value
        switch onEnum(of: outcome) {
        case .linked(let linked):
            sync.error = nil
            return SyncLinkedCode(code: linked.code, link: linked.link)
        case .failed(let failed):
            report(failed.error, waiting: true)
            return nil
        }
    }

    /// Forgets the account here at once and tells the server on the way out, whatever it answers.
    func signOutOfSync() async {
        guard let account = sync.account else { return }
        sync.forget()
        sync.error = nil
        let transport = sync.transport
        _ = await Task.detached { SyncClient(account: account, transport: transport).signOut() }.value
    }

    /// The account off the server for every device; on an error this device stays signed in and says why.
    func deleteSyncAccount() async {
        guard let account = sync.account else { return }
        let transport = sync.transport
        let error = await Task.detached { SyncClient(account: account, transport: transport).deleteAccount() }.value
        if let error { return report(error, waiting: true) }
        sync.forget()
        sync.error = nil
    }

    /// A quiet error waits for the next trigger unless the learner is waiting on this one;
    /// a token that no longer counts forgets the account and says so where the sign-in starts.
    private func report(_ error: SyncError, waiting: Bool) {
        if error == .signedOut { sync.forget() }
        if error.quiet, !waiting { return }
        sync.error = error
    }

    /// Whether anything stands over the tabs: a drill, the listening run, a session, the story and a sheet
    /// are each presented over the window's root; one on its way out no longer counts.
    private var screenCovered: Bool {
        func covered(_ controller: UIViewController) -> Bool {
            if let presented = controller.presentedViewController, !presented.isBeingDismissed { return true }
            return controller.children.contains(where: covered)
        }
        return UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .compactMap(\.rootViewController)
            .contains(where: covered)
    }
}

/// A code another device signs in with: grouped for reading, and as the link its QR carries.
struct SyncLinkedCode: Identifiable {
    let code: String
    let link: String
    var id: String { link }
}
