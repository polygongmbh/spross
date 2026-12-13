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
/// which a segmented control would cut. Each names the topic groups it adds, from `pair` once it is built.
struct PlacementLevelGrid: View {
    let pair: PlacementPair?
    let selected: PlacementLevel
    let onPick: (PlacementLevel) -> Void

    var body: some View {
        EvenGrid(columns: 2, spacing: Theme.spacing.sm) {
            ForEach(PlacementLevel.allCases, id: \.self) { level in
                Button { onPick(level) } label: {
                    PickTile(picked: selected == level) {
                        VStack(spacing: 0) {
                            level.label
                                .lineLimit(1)
                                .minimumScaleFactor(0.8)
                            if let groups = pair?.addedGroups(level) {
                                Text(verbatim: groups)
                                    .font(Theme.typography.caption)
                                    .foregroundStyle(Theme.colors.textSecondary)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                        .multilineTextAlignment(.center)
                        .padding(.vertical, Theme.spacing.xs)
                        .frame(maxHeight: .infinity)
                    }
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selected == level ? .isSelected : [])
            }
        }
    }
}

/// Cells in `columns` equal columns, every one as tall as the tallest, so a longer subtitle grows the whole grid.
private struct EvenGrid: Layout {
    let columns: Int
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.replacingUnspecifiedDimensions().width
        let cell = cellSize(width: width, subviews: subviews)
        let rows = (subviews.count + columns - 1) / columns
        return CGSize(width: width, height: CGFloat(rows) * cell.height + CGFloat(max(rows - 1, 0)) * spacing)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let cell = cellSize(width: bounds.width, subviews: subviews)
        for (i, subview) in subviews.enumerated() {
            let origin = CGPoint(x: bounds.minX + CGFloat(i % columns) * (cell.width + spacing),
                                 y: bounds.minY + CGFloat(i / columns) * (cell.height + spacing))
            subview.place(at: origin, proposal: ProposedViewSize(cell))
        }
    }

    private func cellSize(width: CGFloat, subviews: Subviews) -> CGSize {
        let cellWidth = (width - CGFloat(columns - 1) * spacing) / CGFloat(columns)
        let height = subviews.map { $0.sizeThatFits(ProposedViewSize(width: cellWidth, height: nil)).height }.max() ?? 0
        return CGSize(width: cellWidth, height: height)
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
/// Committing the level runs the check and then the areas to start with (`placementFlow`).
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
            PlacementLevelGrid(pair: pair, selected: draft.level) { draft.choose($0, on: pair?.ladder) }
            PlacementCountLine(ladder: pair?.ladder, throughArea: draft.throughArea)
        }
    }
}
