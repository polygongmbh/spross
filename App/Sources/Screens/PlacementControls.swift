import SwiftUI
import SprossKern

/// The level being chosen for a new box, before anything is placed.
/// `throughArea` follows the level's floor, or where a check reached; where the ladder is not loaded yet it waits for `rebase`.
struct PlacementDraft: Equatable {
    var level: PlacementLevel = .starting
    var throughArea: String?
    /// The areas to start with; none takes the areas in order.
    var startAreas: Set<String> = []

    /// The picked areas in the list's order.
    func orderedStartAreas(on ladder: PlacementLadder?) -> [String] {
        ladder?.areasAfter(throughArea: throughArea).filter { startAreas.contains($0) } ?? []
    }

    func pick(on ladder: PlacementLadder?) -> PlacementPick {
        PlacementPick(throughArea: throughArea, startAreas: orderedStartAreas(on: ladder))
    }

    /// `area` picked or unpicked; nil picks none, the areas in order.
    mutating func toggleStart(_ area: String?) {
        guard let area else { startAreas = []; return }
        if startAreas.contains(area) { startAreas.remove(area) } else { startAreas.insert(area) }
    }

    /// A level tapped: its floor, discarding any check.
    mutating func choose(_ level: PlacementLevel, on ladder: PlacementLadder?) {
        self.level = level
        throughArea = ladder?.floor(level: level)
        keepStartArea(on: ladder)
    }

    /// A finished check: where it reached, and the level that stands at.
    mutating func checked(through area: String?, on ladder: PlacementLadder) {
        throughArea = area
        level = ladder.level(throughArea: area)
        keepStartArea(on: ladder)
    }

    /// The same level on another pair's ladder.
    mutating func rebase(on ladder: PlacementLadder) {
        choose(level, on: ladder)
    }

    private mutating func keepStartArea(on ladder: PlacementLadder?) {
        guard let ladder else { return }
        startAreas = Set(orderedStartAreas(on: ladder))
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

/// The question a new box asks: how much of the learning language the learner knows, and what that places;
/// a check that can raise it, and an area to start with.
struct PlacementSection: View {
    let pair: PlacementPair?
    /// The learning language, as the question names it.
    let languageName: String
    @Binding var draft: PlacementDraft

    @Environment(\.locale) private var locale
    @State private var checking = false
    @State private var pickingArea = false

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.md) {
            VStack(alignment: .leading, spacing: Theme.spacing.sm) {
                Text("onboarding.level.question \(languageName)")
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.textPrimary)
                PlacementLevelGrid(selected: draft.level) { draft.choose($0, on: pair?.ladder) }
                PlacementCountLine(ladder: pair?.ladder, throughArea: draft.throughArea)
                Button("placement.check.offer") { checking = true }
                    .font(Theme.typography.subheadline)
                    .disabled(pair == nil)
            }
            startAreaRow
        }
        .paneSheet(isPresented: $checking) {
            if let pair {
                PlacementCheckSheet(pair: pair, floor: pair.ladder.floor(level: draft.level),
                                    languageName: languageName) { draft.checked(through: $0, on: pair.ladder) }
                    .environment(\.locale, locale)
            }
        }
        .paneSheet(isPresented: $pickingArea) {
            if let pair {
                PlacementAreaPicker(pair: pair, throughArea: draft.throughArea, selected: draft.startAreas) {
                    draft.toggleStart($0)
                }
                .environment(\.locale, locale)
            }
        }
    }

    private var startAreaRow: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Text("placement.shelf.question")
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textPrimary)
            Button { pickingArea = true } label: {
                HStack(spacing: Theme.spacing.xs) {
                    let areas = draft.orderedStartAreas(on: pair?.ladder)
                    if let pair, !areas.isEmpty {
                        Text(verbatim: areas.map { "\(pair.naming.emoji(area: $0)) \(pair.naming.title(area: $0))" }
                            .joined(separator: ", "))
                            .lineLimit(1)
                    } else {
                        Text("placement.shelf.pick")
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.up.chevron.down").font(.caption2)
                }
                .font(Theme.typography.subheadline)
                .foregroundStyle(Theme.colors.textPrimary)
                .padding(.vertical, Theme.spacing.sm)
                .padding(.horizontal, Theme.spacing.md)
                .frame(minHeight: 44)
                .background(
                    RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                        .fill(Theme.colors.surfaceTint)
                )
            }
            .buttonStyle(.plain)
            .disabled(pair == nil)
        }
    }
}
