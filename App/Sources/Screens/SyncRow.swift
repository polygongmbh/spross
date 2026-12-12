import SprossKern
import SwiftUI

/// Settings' Sync section: one email account keeps the box the same on every device (`docs/sync.md`).
/// Signed out it asks for an address, or for another device's code (`SyncDeviceSignInSheet`);
/// with a code on its way, for that code; signed in it says when the last sync ran and offers
/// a code for another device (`SyncAddDeviceSheet`), signing out and deleting the account.
///
/// Every request is `AppModel+Sync`'s. A step the learner waits on shows any error under it;
/// a background sync never raises anything, and leaves only the line its error has, if any.
struct SyncRow: View {
    let model: AppModel

    @State private var email = ""
    @State private var code = ""
    @State private var working = false
    /// The error of the sign-in step the learner is waiting on.
    @State private var stepError: SyncError?
    @State private var signingInWithDevice = false
    @State private var linked: SyncLinkedCode?
    @State private var confirmingSignOut = false
    @State private var confirmingDelete = false

    private var sync: SyncState { model.sync }

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            title
            if let account = sync.account {
                signedIn(account)
            } else if let pending = sync.pendingEmail {
                codeSent(pending)
            } else {
                signedOut
            }
        }
        .paneSheet(isPresented: $signingInWithDevice) { SyncDeviceSignInSheet(model: model) }
        .paneSheet(item: $linked) { SyncAddDeviceSheet(linked: $0) }
        .confirmationDialog("settings.sync.signOutConfirm", isPresented: $confirmingSignOut,
                            titleVisibility: .visible) {
            Button("settings.sync.signOut") { Task { await model.signOutOfSync() } }
            Button("common.cancel", role: .cancel) {}
        }
        .confirmationDialog("settings.sync.deleteConfirm", isPresented: $confirmingDelete,
                            titleVisibility: .visible) {
            Button("settings.sync.deleteButton", role: .destructive) { deleteAccount() }
            Button("common.cancel", role: .cancel) {}
        }
    }

    private var title: some View {
        HStack(spacing: Theme.spacing.sm) {
            SettingTitle("settings.sync.title", icon: "arrow.triangle.2.circlepath")
            Text("settings.sync.beta")
                .font(Theme.typography.badge)
                .foregroundStyle(Theme.colors.accent)
                .padding(.horizontal, Theme.spacing.sm)
                .padding(.vertical, Theme.spacing.xs / 2)
                .background(Theme.colors.accent.opacity(Palette.shared.WASH), in: Capsule())
        }
    }

    // MARK: Signed out

    private var signedOut: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            caption("settings.sync.hint")
            SyncField(placeholder: "settings.sync.email", text: $email)
                .keyboardType(.emailAddress)
                .textContentType(.emailAddress)
                .submitLabel(.send)
                .onSubmit(sendCode)
            HStack(spacing: Theme.spacing.sm) {
                action("settings.sync.sendCode", icon: "envelope",
                       enabled: !working && SyncInput.shared.email(text: email) != nil, perform: sendCode)
                if working { ProgressView().controlSize(.small) }
            }
            SyncErrorLine(error: stepError ?? sync.error)
            action("settings.sync.withDevice", icon: "qrcode.viewfinder", enabled: !working) {
                stepError = nil
                sync.error = nil
                signingInWithDevice = true
            }
        }
    }

    private func sendCode() {
        guard let address = SyncInput.shared.email(text: email) else { return }
        step { await model.requestSyncCode(address) } then: { code = "" }
    }

    // MARK: Code sent

    private func codeSent(_ address: String) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Text("settings.sync.codeSent \(address)")
                .font(Theme.typography.subheadline)
                .foregroundStyle(Theme.colors.textPrimary)
            SyncField(placeholder: "settings.sync.code", text: $code)
                .keyboardType(.numberPad)
                .textContentType(.oneTimeCode)
            HStack(spacing: Theme.spacing.sm) {
                action("settings.sync.signIn", icon: "person.crop.circle.badge.checkmark",
                       enabled: !working && SyncInput.shared.code(text: code) != nil, perform: verify)
                if working { ProgressView().controlSize(.small) }
            }
            SyncErrorLine(error: stepError)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Theme.spacing.lg) { codeSentAlternatives(address) }
                VStack(alignment: .leading, spacing: Theme.spacing.sm) { codeSentAlternatives(address) }
            }
        }
    }

    @ViewBuilder
    private func codeSentAlternatives(_ address: String) -> some View {
        action("settings.sync.resend", icon: "arrow.clockwise", enabled: !working) {
            code = ""
            step { await model.requestSyncCode(address) }
        }
        action("settings.sync.otherAddress", icon: "at", enabled: !working) {
            stepError = nil
            code = ""
            sync.pendingEmail = nil
        }
    }

    private func verify() {
        guard let digits = SyncInput.shared.code(text: code) else { return }
        step { await model.verifySyncCode(digits) } then: { code = "" }
    }

    // MARK: Signed in

    private func signedIn(_ account: SyncAccount) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Text("settings.sync.signedIn \(account.email)")
                .font(Theme.typography.subheadline)
                .foregroundStyle(Theme.colors.textPrimary)
            status
            SyncErrorLine(error: sync.error)
            VStack(alignment: .leading, spacing: Theme.spacing.md) {
                action("settings.sync.now", icon: "arrow.triangle.2.circlepath", enabled: !sync.running) {
                    sync.error = nil
                    Task { await model.runSync(.learner) }
                }
                HStack(spacing: Theme.spacing.sm) {
                    action("settings.sync.addDevice", icon: "qrcode", enabled: !working, perform: addDevice)
                    if working { ProgressView().controlSize(.small) }
                }
                action("settings.sync.signOut", icon: "rectangle.portrait.and.arrow.right", enabled: !working) {
                    confirmingSignOut = true
                }
                action("settings.sync.delete", icon: "trash", color: Theme.colors.wrong, enabled: !working) {
                    confirmingDelete = true
                }
            }
            .padding(.top, Theme.spacing.xs)
        }
    }

    /// Syncing, else how long ago the last sync was, kept current while the page stands.
    @ViewBuilder
    private var status: some View {
        if sync.running {
            HStack(spacing: Theme.spacing.xs) {
                ProgressView().controlSize(.small)
                caption("settings.sync.syncing")
            }
        } else if let last = sync.lastSynced {
            TimelineView(.periodic(from: .now, by: 30)) { _ in
                caption("settings.sync.lastSynced \(last.formatted(.relative(presentation: .named).locale(model.knownLocale)))")
            }
        } else {
            caption("settings.sync.notYet")
        }
    }

    private func addDevice() {
        working = true
        Task {
            linked = await model.syncLinkCode()
            working = false
        }
    }

    private func deleteAccount() {
        working = true
        Task {
            await model.deleteSyncAccount()
            working = false
        }
    }

    // MARK: Parts

    /// A sign-in step: its error replaces the last one, and `then` follows only where it went through.
    private func step(_ request: @escaping () async -> SyncError?, then done: (() -> Void)? = nil) {
        working = true
        stepError = nil
        sync.error = nil
        Task {
            let error = await request()
            working = false
            stepError = error
            if error == nil { done?() }
        }
    }

    private func caption(_ text: LocalizedStringKey) -> some View {
        Text(text)
            .font(Theme.typography.caption)
            .foregroundStyle(Theme.colors.textSecondary)
    }

    private func action(_ title: LocalizedStringKey, icon: String, color: Color = Theme.colors.accent,
                        enabled: Bool = true, perform: @escaping () -> Void) -> some View {
        Button(action: perform) {
            LinkLabel(title, icon: icon, color: enabled ? color : Theme.colors.textSecondary,
                      font: Theme.typography.subheadline)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }
}

/// What a sync or a sign-in step says went wrong, in the error's own words; nothing without one.
struct SyncErrorLine: View {
    let error: SyncError?

    var body: some View {
        if let error {
            Text(Self.text(error))
                .font(Theme.typography.caption)
                .foregroundStyle(Theme.colors.wrong)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    static func text(_ error: SyncError) -> LocalizedStringKey {
        switch error {
        case .offline: "settings.sync.error.offline"
        case .busy: "settings.sync.error.busy"
        case .server, .conflict: "settings.sync.error.server"
        case .signedOut: "settings.sync.error.signedOut"
        case .wrongCode: "settings.sync.error.wrongCode"
        case .tooLarge: "settings.sync.error.tooLarge"
        case .newerApp: "settings.sync.error.newerApp"
        case .unreadable: "settings.sync.error.unreadable"
        }
    }
}

/// The recessed field the section's address and codes are typed into, as the name field is drawn (`NameField`);
/// none of them is a word, so nothing capitalizes or corrects it.
struct SyncField: View {
    let placeholder: LocalizedStringKey
    @Binding var text: String

    var body: some View {
        TextField(placeholder, text: $text)
            .font(Theme.typography.body)
            .foregroundStyle(Theme.colors.textPrimary)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            .padding(.vertical, Theme.spacing.sm)
            .padding(.horizontal, Theme.spacing.md)
            .frame(minHeight: 44, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                    .fill(Theme.colors.surfaceTint)
            )
    }
}
