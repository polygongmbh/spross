import SwiftUI
import SprossKern

/// The level being chosen for a new box, before anything is placed.
/// `throughArea` follows the level's floor, or where a check reached; where the ladder is not loaded yet it waits for `rebase`.
struct PlacementDraft: Equatable {
    var level: PlacementLevel = .starting
    var throughArea: String?
    /// The areas to start with; none takes the areas in order.
    var startAreas: Set<String> = []
    /// The check's first answers, which the placement books; none until a check ends.
    var answers: [PlacementAnswer] = []

    /// The picked areas in the list's order.
    func orderedStartAreas(on ladder: PlacementLadder?) -> [String] {
        ladder?.areasAfter(throughArea: throughArea).filter { startAreas.contains($0) } ?? []
    }

    func pick(on ladder: PlacementLadder?) -> PlacementPick {
        PlacementPick(throughArea: throughArea, startAreas: orderedStartAreas(on: ladder), answers: answers)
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
        answers = []
        keepStartArea(on: ladder)
    }

    /// A finished check: where it reached, the level that stands at, and its answers.
    mutating func checked(through area: String?, answers: [PlacementAnswer], on ladder: PlacementLadder) {
        throughArea = area
        self.answers = answers
        level = ladder.level(throughArea: area)
        keepStartArea(on: ladder)
    }

    /// Whether committing the level opens another step (`PlacementFlow.afterLevel`), so its button reads Next.
    func leadsOn(on ladder: PlacementLadder, box: BoxState? = nil) -> Bool {
        PlacementFlow(ladder: ladder, box: box).afterLevel(level: level) != nil
    }

    /// The baseline the check refines once the level is committed; nil asks nothing ("Just starting", or no ladder yet).
    func checkFloor(on ladder: PlacementLadder?) -> String? {
        ladder?.floor(level: level)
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
    /// The level's name, as the level list and the settings row show it.
    var label: Text {
        switch self {
        case .starting: Text("placement.level.starting")
        case .basics: Text("placement.level.basics")
        case .gettingBy: Text("placement.level.gettingBy")
        case .comfortable: Text("placement.level.comfortable")
        }
    }
}

/// The four levels as one grouped list, a row each with the topic groups it adds below its name (from `pair` once it is built),
/// the picked one checked as a system single-choice list checks it.
struct PlacementLevelList: View {
    let pair: PlacementPair?
    let selected: PlacementLevel
    let onPick: (PlacementLevel) -> Void

    var body: some View {
        VStack(spacing: 0) {
            ForEach(PlacementLevel.allCases, id: \.self) { level in
                if level != PlacementLevel.allCases.first {
                    Divider().padding(.leading, Theme.spacing.lg)
                }
                row(level)
            }
        }
        .background(Theme.colors.surface, in: RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous))
    }

    private func row(_ level: PlacementLevel) -> some View {
        Button { onPick(level) } label: {
            HStack(spacing: Theme.spacing.md) {
                VStack(alignment: .leading, spacing: 2) {
                    level.label
                        .font(Theme.typography.body)
                        .foregroundStyle(Theme.colors.textPrimary)
                    if let groups = pair?.addedGroups(level) {
                        Text(verbatim: groups)
                            .font(Theme.typography.caption)
                            .foregroundStyle(Theme.colors.textSecondary)
                    }
                }
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
                Image(systemName: "checkmark")
                    .fontWeight(.semibold)
                    .foregroundStyle(Theme.colors.accent)
                    .opacity(selected == level ? 1 : 0)
            }
            .padding(.horizontal, Theme.spacing.lg)
            .padding(.vertical, Theme.spacing.md)
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected == level ? .isSelected : [])
    }
}

/// How many of the pair's single words a placement through `throughArea` marks as known — the pair's total too where it marks none.
struct PlacementCountLine: View {
    let ladder: PlacementLadder?
    let throughArea: String?

    @Environment(\.locale) private var locale

    var body: some View {
        if let ladder {
            Group {
                if throughArea == nil {
                    Text("placement.count.none \(ladder.wordCount.counted(locale))")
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
/// Committing the level runs the check and then the areas to start with (`placementCommit`).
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
            PlacementLevelList(pair: pair, selected: draft.level) { draft.choose($0, on: pair?.ladder) }
            PlacementCountLine(ladder: pair?.ladder, throughArea: draft.throughArea)
        }
    }
}
