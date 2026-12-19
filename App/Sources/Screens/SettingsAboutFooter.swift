import SwiftUI

/// The foot of the settings: the version, the feedback mail, the tour and the credits sheet.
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
        VStack(spacing: Theme.spacing.sm) {
            VStack(alignment: .leading, spacing: 0) {
                tourButton
                if let url = feedbackURL {
                    Divider().overlay(Theme.colors.separator)
                    Link(destination: url) {
                        LinkLabel("settings.feedback", icon: "envelope", font: Theme.typography.subheadline)
                            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
                Divider().overlay(Theme.colors.separator)
                creditsButton
            }
            .panelSurface(vertical: Theme.spacing.xs)

            Text(versionText)
                .font(Theme.typography.caption)
                .foregroundStyle(Theme.colors.textSecondary)
                .monospacedDigit()
                .frame(maxWidth: .infinity)
        }
        .paneSheet(isPresented: $creditsPresented) {
            // why: a sheet leaves the chrome language behind, and credits are
            // chrome — hand it the locale the settings block renders in.
            CreditsView(model: model).environment(\.locale, locale)
        }
    }

    private var tourButton: some View {
        Button {
            model.showTour()
        } label: {
            LinkLabel("settings.tour", icon: "sparkles", font: Theme.typography.subheadline)
                .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    /// Attribution for the bundled pronunciation recordings — a license
    /// obligation, not a courtesy: BY and BY-SA both ask for the speaker
    /// by name, so the surface ships with the audio. The same sheet carries the
    /// Impressum and the privacy policy, which is why the row names both.
    private var creditsButton: some View {
        Button {
            creditsPresented = true
        } label: {
            LinkLabel("credits.title", icon: "info.circle", font: Theme.typography.subheadline)
                .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private var feedbackURL: URL? {
        let subject = versionText.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        return URL(string: "mailto:\(Legal.contactAddress)?subject=\(subject)")
    }
}
