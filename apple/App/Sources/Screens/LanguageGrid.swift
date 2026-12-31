import SwiftUI

/// One question's languages as compact tiles: the flag and the language's own name,
/// with its name in the reader's language underneath,
/// three or more to a row as the window allows, the picked one tinted and edged in the accent.
///
/// A tile carries no second control for the choice — the tint and the edge say it, and
/// the row stays within one tap floor, so both of the pair's questions can stand open on the page
/// instead of taking turns on it.
struct LanguageGrid: View {
    let codes: [String]
    let selected: String?
    /// The tile's own words, from `LanguageChoices.tileLabel`.
    let title: (String) -> String
    /// The second line under a tile, from `LanguageChoices.tileSubtitle`.
    let subtitle: (String) -> String?
    /// What a screen reader calls the same tile: both names, since a flag alone is not
    /// identifiable by ear.
    let spoken: (String) -> String
    let onPick: (String) -> Void

    /// why: scaled — the tile has to hold the same name at every text size, so a large
    /// reader gets two columns and an accessibility one a single column rather than an ellipsis.
    @ScaledMetric(relativeTo: .subheadline) private var minTileWidth: CGFloat = 104

    private var columns: [GridItem] {
        [GridItem(.adaptive(minimum: minTileWidth), spacing: Theme.spacing.sm)]
    }

    var body: some View {
        LazyVGrid(columns: columns, spacing: Theme.spacing.sm) {
            ForEach(codes, id: \.self) { code in
                Button { onPick(code) } label: { tile(code) }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text(verbatim: spoken(code)))
                    .accessibilityAddTraits(selected == code ? .isSelected : [])
            }
        }
    }

    private func tile(_ code: String) -> some View {
        PickTile(picked: selected == code) {
            // why: a tile without a second line ("English" in an English UI) still holds room for one, so a large
            // text size grows the whole grid evenly; at the default size both lines fit the tap floor.
            ZStack {
                names(code, subtitle: " ").hidden()
                names(code, subtitle: subtitle(code))
            }
        }
    }

    private func names(_ code: String, subtitle: String?) -> some View {
        VStack(spacing: 0) {
            Text(verbatim: title(code))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            if let subtitle {
                Text(verbatim: subtitle)
                    .font(Theme.typography.caption)
                    .foregroundStyle(Theme.colors.textSecondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
            }
        }
    }
}

/// One tile of a single-choice grid: a one-line label on the surface,
/// the picked one tinted and edged in the accent.
struct PickTile<Label: View>: View {
    let picked: Bool
    @ViewBuilder var label: Label

    var body: some View {
        label
            .font(Theme.typography.subheadline)
            .foregroundStyle(Theme.colors.textPrimary)
            .padding(.horizontal, Theme.spacing.sm)
            .frame(maxWidth: .infinity, minHeight: 44) // card-parity: a one-line choice's tap floor, not a card reserve
            .background(
                RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                    .fill(picked ? Theme.colors.surfaceTint : Theme.colors.surface)
                    .overlay(
                        RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                            .strokeBorder(picked ? Theme.colors.accent : Theme.colors.separator,
                                          lineWidth: picked ? 2 : 1)
                    )
            )
    }
}
