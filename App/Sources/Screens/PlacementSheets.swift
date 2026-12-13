import SwiftUI
import SprossKern

/// A learning language picked in settings that this device holds no box for:
/// how much of it the learner knows, then the check and the areas to start with (`placementFlow`), asked before the switch.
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
        }
        .placementFlow(isPresented: $committing, pair: pair, languageName: languageName, draft: $draft) { pick in
            onStart(pick)
            dismiss()
        }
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

/// Moving an existing box to another level, refined by the check, then the areas to start with (`placementFlow`):
/// raising adds words, lowering takes back placed words nobody answered. `onApply` gets the pick.
struct PlacementAdjustSheet: View {
    let pair: PlacementPair
    let box: BoxState?
    let languageName: String
    let onApply: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var draft: PlacementDraft
    @State private var committing = false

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
                        PlacementLevelGrid(pair: pair, selected: draft.level) { draft.choose($0, on: pair.ladder) }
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
        }
        .placementFlow(isPresented: $committing, pair: pair, box: box, languageName: languageName, draft: $draft) { pick in
            onApply(pick)
            dismiss()
        }
        .tint(Theme.colors.accent)
        .presentationDetents([.medium, .large])
    }
}
