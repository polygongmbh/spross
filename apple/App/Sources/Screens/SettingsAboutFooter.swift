import SwiftUI

/// The foot of the settings: the feedback mail and the credits sheet as links, with the version beside them.
struct SettingsAboutFooter: View {
    let model: AppModel

    @State private var creditsPresented = false
    @Environment(\.locale) private var locale

    private var versionText: String {
        // why: the build number is always 1 here — showing "(1)" reads odd;
        // the marketing version alone identifies feedback mails fine.
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?"
        #if DEBUG
        return "Spross Dev v\(version)"
        #else
        return "Spross v\(version)"
        #endif
    }

    var body: some View {
        // why: German labels outgrow a narrow phone — the version then drops to its own line.
        ViewThatFits(in: .horizontal) {
            HStack(spacing: Theme.spacing.md) {
                links
                separator
                version
            }
            VStack(spacing: 0) {
                HStack(spacing: Theme.spacing.md) { links }
                version
            }
        }
        .frame(maxWidth: .infinity)
        .paneSheet(isPresented: $creditsPresented) {
            // why: a sheet leaves the chrome language behind, and credits are
            // chrome — hand it the locale the settings block renders in.
            CreditsView(model: model).environment(\.locale, locale)
        }
    }

    @ViewBuilder private var links: some View {
        if let url = feedbackURL {
            Link(destination: url) {
                LinkLabel("settings.feedback", font: Theme.typography.subheadline)
                    .frame(minHeight: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            separator
        }
        creditsButton
    }

    private var separator: some View {
        Text(verbatim: "·")
            .font(Theme.typography.subheadline)
            .foregroundStyle(Theme.colors.textSecondary)
            .accessibilityHidden(true)
    }

    private var version: some View {
        Text(versionText)
            .font(Theme.typography.caption)
            .foregroundStyle(Theme.colors.textSecondary)
            .monospacedDigit()
            .fixedSize()
    }

    /// Attribution for the bundled pronunciation recordings — a license
    /// obligation, not a courtesy: BY and BY-SA both ask for the speaker
    /// by name, so the surface ships with the audio. The same sheet carries the
    /// Impressum and the privacy policy, which is why the row names both.
    private var creditsButton: some View {
        Button {
            creditsPresented = true
        } label: {
            LinkLabel("credits.title", font: Theme.typography.subheadline)
                .frame(minHeight: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private var feedbackURL: URL? {
        let subject = versionText.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        return URL(string: "mailto:\(Legal.contactAddress)?subject=\(subject)")
    }
}
