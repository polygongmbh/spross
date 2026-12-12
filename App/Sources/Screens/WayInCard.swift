import SwiftUI

/// The face Home's ways in share — listening and the companion: the emoji
/// leads, the title names the mode once, and the subtitle carries what the
/// name cannot. The whole card is the tap target.
struct WayInCard: View {
    let emoji: String
    let title: Text
    let subtitle: Text

    var body: some View {
        HStack(alignment: .top, spacing: Theme.spacing.md) {
            Text(verbatim: emoji)
                .font(.system(size: 30)) // card-parity: the size of the meadow chips' glyphs, not a card prompt
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: Theme.spacing.xs) {
                title
                    .font(Theme.typography.title)
                    .foregroundStyle(Theme.colors.textPrimary)
                subtitle
                    .font(Theme.typography.subheadline)
                    .foregroundStyle(Theme.colors.textSecondary)
                    .multilineTextAlignment(.leading)
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.right")
                .font(.title3)
                .foregroundStyle(Theme.colors.textSecondary)
                .accessibilityHidden(true)
        }
        .homeCard(alignment: .leading)
    }
}
