import SwiftUI
import SprossKern

/// A learning language picked in settings that this device holds no box for:
/// how much of it the learner knows, then the check and the areas to start with (`placementCommit`), asked before the switch.
/// Cancel switches nothing.
struct PlacementStartSheet: View {
    let model: AppModel
    let source: String
    let target: String
    let onStart: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var draft = PlacementDraft()
    @State private var pair: PlacementPair?
    @State private var committing = false
    @State private var pickingAreas = false
    @State private var result: Text?

    private var languageName: String { LanguageNames.display(target, catalog: model.catalog) }

    var body: some View {
        NavigationStack {
            ScrollView {
                PlacementSection(pair: pair, languageName: languageName, draft: $draft)
                    .barAwarePadding(Theme.spacing.xl)
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: confirm)
            .navigationDestination(isPresented: $pickingAreas) {
                if let pair {
                    PlacementAreasStep(pair: pair, box: nil, draft: $draft, result: result,
                                       confirm: BarAction("common.done", .done) { start(draft.pick(on: pair.ladder)) })
                }
            }
        }
        .placementCommit($committing, pair: pair, draft: $draft,
                         onAreas: { result = $0; pickingAreas = true }, onDone: start)
        .tint(Theme.colors.accent)
        .presentationDetents([.medium, .large])
        .task {
            guard let catalog = model.catalog else { return }
            let built = await PlacementPair.build(catalog: catalog, source: source, target: target)
            pair = built
            draft.rebase(on: built.ladder)
        }
    }

    /// Next while a step follows the level, Start where committing it opens the language at once.
    private var confirm: BarAction {
        if pair.map({ draft.leadsOn(on: $0.ladder) }) ?? true {
            BarAction("common.next", .next, enabled: pair != nil) { committing = true }
        } else {
            BarAction("placement.start", .start) { committing = true }
        }
    }

    private func start(_ pick: PlacementPick) {
        onStart(pick)
        dismiss()
    }
}

/// The Box's level row, opening the sheet that adjusts the placement (`AppModel.adjustPlacement`).
struct PlacementAdjustRow: View {
    let model: AppModel
    /// Asks whether the level fits, while the learner is settling in (`BoxStatistics.settlingIn`).
    let early: Bool

    /// The current box's pair, built once per join.
    @State private var pair: PlacementPair?
    @State private var adjusting = false

    private var joinKey: String {
        "\(model.sourceLanguage)-\(model.targetLanguage ?? "")-\(model.cardTotal)"
    }

    var body: some View {
        Button { adjusting = true } label: {
            HStack(spacing: Theme.spacing.sm) {
                VStack(alignment: .leading, spacing: Theme.spacing.xs) {
                    if early {
                        Text("placement.adjust.early")
                            .font(Theme.typography.subheadline)
                            .foregroundStyle(Theme.colors.textSecondary)
                    }
                    SettingTitle("placement.adjust.title", icon: "chart.bar")
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .font(.caption)
                    .foregroundStyle(Theme.colors.textSecondary)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(pair == nil)
        .task(id: joinKey) {
            guard let catalog = model.catalog, let target = model.targetLanguage else { return }
            pair = await PlacementPair.build(catalog: catalog, source: model.sourceLanguage, target: target)
        }
        .paneSheet(isPresented: $adjusting) {
            if let pair, let box = model.box {
                PlacementAdjustSheet(pair: pair, box: box) {
                    model.adjustPlacement($0)
                }
            }
        }
    }
}

/// Moving an existing box to another level, refined by the check, then the areas to start with (`placementCommit`):
/// raising adds words, lowering takes back placed words nobody answered. `onApply` gets the pick.
/// It opens on the level the box has reached, which only another level commits.
struct PlacementAdjustSheet: View {
    let pair: PlacementPair
    let box: BoxState
    let onApply: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    private let reached: PlacementLevel
    @State private var draft: PlacementDraft
    @State private var committing = false
    @State private var pickingAreas = false
    @State private var result: Text?

    init(pair: PlacementPair, box: BoxState, onApply: @escaping (PlacementPick) -> Void) {
        self.pair = pair
        self.box = box
        self.onApply = onApply
        reached = pair.ladder.reached(box: box)
        _draft = State(initialValue: PlacementDraft(level: reached, throughArea: pair.ladder.floor(level: reached)))
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                    VStack(alignment: .leading, spacing: Theme.spacing.sm) {
                        PlacementLevelList(pair: pair, selected: draft.level) { draft.choose($0, on: pair.ladder) }
                        PlacementCountLine(ladder: pair.ladder, throughArea: draft.throughArea)
                    }
                    Text("placement.adjust.hint")
                        .font(Theme.typography.caption)
                        .foregroundStyle(Theme.colors.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .barAwarePadding(Theme.spacing.xl)
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationTitle("placement.adjust.title")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: draft.leadsOn(on: pair.ladder, box: box)
                                     ? BarAction("common.next", .next, enabled: draft.level != reached) { committing = true }
                                     : BarAction("placement.apply", .done, enabled: draft.level != reached) { committing = true })
            .navigationDestination(isPresented: $pickingAreas) {
                PlacementAreasStep(pair: pair, box: box, draft: $draft, result: result,
                                   confirm: BarAction("common.done", .done) { apply(draft.pick(on: pair.ladder)) })
            }
        }
        .placementCommit($committing, pair: pair, box: box, draft: $draft,
                         onAreas: { result = $0; pickingAreas = true }, onDone: apply)
        .tint(Theme.colors.accent)
        .presentationDetents([.medium, .large])
    }

    private func apply(_ pick: PlacementPick) {
        onApply(pick)
        dismiss()
    }
}
