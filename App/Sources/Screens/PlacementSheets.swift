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
        .placementCommit($committing, pair: pair, languageName: languageName, draft: $draft,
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

/// Settings' level row: the level the box was placed at and the words that placed, or that none was chosen.
/// Tapping it adjusts the placement (`AppModel.adjustPlacement`).
struct PlacementSettingsRow: View {
    let model: AppModel

    /// The current box's pair, built once per join.
    @State private var pair: PlacementPair?
    @State private var adjusting = false

    private var ladder: PlacementLadder? { pair?.ladder }
    @Environment(\.locale) private var locale

    private var joinKey: String {
        "\(model.sourceLanguage)-\(model.targetLanguage ?? "")-\(model.cardTotal)"
    }

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            SettingTitle("placement.settings.title", icon: "chart.bar")
            Button { adjusting = true } label: {
                HStack(spacing: Theme.spacing.xs) {
                    value
                        .font(Theme.typography.subheadline)
                        .foregroundStyle(Theme.colors.textPrimary)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right")
                        .font(.caption)
                        .foregroundStyle(Theme.colors.textSecondary)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(ladder == nil)
        }
        .task(id: joinKey) {
            guard let catalog = model.catalog, let target = model.targetLanguage else { return }
            pair = await PlacementPair.build(catalog: catalog, source: model.sourceLanguage, target: target)
        }
        .paneSheet(isPresented: $adjusting) {
            if let pair {
                PlacementAdjustSheet(pair: pair, box: model.box,
                                     languageName: LanguageNames.display(pair.target, catalog: pair.catalog)) {
                    model.adjustPlacement($0)
                }
            }
        }
    }

    @ViewBuilder
    private var value: some View {
        if let ladder, let placement = model.box?.placement {
            let words = ladder.wordsThrough(throughArea: placement.throughArea).counted(locale)
            Text("placement.settings.value \(ladder.level(throughArea: placement.throughArea).label) \(words)")
        } else {
            Text("placement.settings.unset")
        }
    }
}

/// Moving an existing box to another level, refined by the check, then the areas to start with (`placementCommit`):
/// raising adds words, lowering takes back placed words nobody answered. `onApply` gets the pick.
struct PlacementAdjustSheet: View {
    let pair: PlacementPair
    let box: BoxState?
    let languageName: String
    let onApply: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var draft: PlacementDraft
    @State private var committing = false
    @State private var pickingAreas = false
    @State private var result: Text?

    init(pair: PlacementPair, box: BoxState?, languageName: String, onApply: @escaping (PlacementPick) -> Void) {
        self.pair = pair
        self.box = box
        self.languageName = languageName
        self.onApply = onApply
        let through = box?.placement?.throughArea
        _draft = State(initialValue: PlacementDraft(level: pair.ladder.level(throughArea: through), throughArea: through))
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
            .navigationTitle("placement.settings.title")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: draft.leadsOn(on: pair.ladder, box: box)
                                     ? BarAction("common.next", .next) { committing = true }
                                     : BarAction("placement.apply", .done) { committing = true })
            .navigationDestination(isPresented: $pickingAreas) {
                PlacementAreasStep(pair: pair, box: box, draft: $draft, result: result,
                                   confirm: BarAction("common.done", .done) { apply(draft.pick(on: pair.ladder)) })
            }
        }
        .placementCommit($committing, pair: pair, box: box, languageName: languageName, draft: $draft,
                         onAreas: { result = $0; pickingAreas = true }, onDone: apply)
        .tint(Theme.colors.accent)
        .presentationDetents([.medium, .large])
    }

    private func apply(_ pick: PlacementPick) {
        onApply(pick)
        dismiss()
    }
}
