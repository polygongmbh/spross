import SwiftUI

/// The third section: the pair being learned, whether words are read aloud, the
/// backup, the one destructive door, and the way to who spoke the recordings.
///
/// What stands here is `BoxSettingsSection`'s; this screen only gives it the page.
struct SettingsView: View {
    let model: AppModel

    var body: some View {
        ScrollView {
            BoxSettingsSection(model: model)
                .padding(.top, Theme.spacing.sm)
                .padding(.bottom, Theme.spacing.xl)
        }
        .background(Theme.colors.background.ignoresSafeArea())
        .pageTitle(Text("settings.title"))
    }
}
