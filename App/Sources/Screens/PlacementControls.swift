import SwiftUI
import SprossKern

/// The level being chosen for a new box, before anything is placed.
/// `throughArea` follows the level's floor; where the level is not loaded yet it waits for `rebase`.
struct PlacementDraft: Equatable {
    var level: PlacementLevel = .starting
    var throughArea: String?

    var pick: PlacementPick { PlacementPick(throughArea: throughArea) }

    mutating func choose(_ level: PlacementLevel, on ladder: PlacementLadder?) {
        self.level = level
        throughArea = ladder?.floor(level: level)
    }

    /// The same level on another pair's ladder.
    mutating func rebase(on ladder: PlacementLadder) {
        choose(level, on: ladder)
    }
}

extension PlacementLevel {
    /// The level's name, as the tiles and the settings row show it.
    var label: Text {
        switch self {
        case .starting: Text("placement.level.starting")
        case .basics: Text("placement.level.basics")
        case .gettingBy: Text("placement.level.gettingBy")
        case .comfortable: Text("placement.level.comfortable")
        }
    }
}

/// The four levels as a two-by-two grid of the language page's tiles: the labels run long in German,
/// which a segmented control would cut.
struct PlacementLevelGrid: View {
    let selected: PlacementLevel
    let onPick: (PlacementLevel) -> Void

    private let columns = [GridItem(.flexible(), spacing: Theme.spacing.sm),
                           GridItem(.flexible(), spacing: Theme.spacing.sm)]

    var body: some View {
        LazyVGrid(columns: columns, spacing: Theme.spacing.sm) {
            ForEach(PlacementLevel.allCases, id: \.self) { level in
                Button { onPick(level) } label: {
                    PickTile(picked: selected == level) {
                        level.label
                            .multilineTextAlignment(.center)
                            .minimumScaleFactor(0.8)
                    }
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selected == level ? .isSelected : [])
            }
        }
    }
}

/// How many words a placement through `throughArea` puts in the orchard, of the pair's single words.
struct PlacementCountLine: View {
    let ladder: PlacementLadder?
    let throughArea: String?

    @Environment(\.locale) private var locale

    var body: some View {
        if let ladder {
            Group {
                if throughArea == nil {
                    Text("placement.count.none")
                } else {
                    Text("placement.count \(ladder.wordsThrough(throughArea: throughArea).counted(locale)) \(ladder.wordCount.counted(locale))")
                }
            }
            .font(Theme.typography.caption)
            .foregroundStyle(Theme.colors.textSecondary)
            .fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// The question a new box asks: how much of the learning language the learner knows, and what that places.
struct PlacementSection: View {
    let pair: PlacementPair?
    /// The learning language, as the question names it.
    let languageName: String
    @Binding var draft: PlacementDraft

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Text("onboarding.level.question \(languageName)")
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textPrimary)
            PlacementLevelGrid(selected: draft.level) { draft.choose($0, on: pair?.ladder) }
            PlacementCountLine(ladder: pair?.ladder, throughArea: draft.throughArea)
        }
    }
}
