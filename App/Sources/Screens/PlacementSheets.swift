import SwiftUI
import SprossKern

/// A learning language picked in settings that this device holds no box for:
/// how much of it the learner knows, refined by the check, asked before the switch. Cancel switches nothing.
struct PlacementStartSheet: View {
    let model: AppModel
    let source: String
    let target: String
    let onStart: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var draft = PlacementDraft()
    @State private var pair: PlacementPair?
    @State private var checking = false

    private var languageName: String { LanguageNames.inSentence(target, source: source, catalog: model.catalog) }

    var body: some View {
        NavigationStack {
            ScrollView {
                PlacementSection(pair: pair, languageName: languageName, draft: $draft)
                    .barAwarePadding(Theme.spacing.xl)
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: BarAction("placement.start", .start, enabled: pair != nil) {
                                     if draft.checkFloor(on: pair?.ladder) == nil { start() } else { checking = true }
                                 })
        }
        .placementCheck(isPresented: $checking, pair: pair, floor: draft.checkFloor(on: pair?.ladder),
                        languageName: languageName, onSkip: start) { reached in
            if let pair { draft.checked(through: reached, on: pair.ladder) }
            start()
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

    private func start() {
        onStart(draft.pick(on: pair?.ladder))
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
                PlacementAdjustSheet(pair: pair,
                                     languageName: LanguageNames.inSentence(pair.target, source: pair.source,
                                                                            catalog: pair.catalog),
                                     current: pair.ladder.level(throughArea: model.box?.placement?.throughArea)) {
                    model.adjustPlacement(throughArea: $0)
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

/// Moving an existing box to another level, refined by the check: raising adds words,
/// lowering takes back placed words nobody answered. `onApply` gets the area the words are placed through.
struct PlacementAdjustSheet: View {
    let pair: PlacementPair
    let languageName: String
    let current: PlacementLevel
    let onApply: (String?) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var level: PlacementLevel?
    @State private var checking = false

    private var floor: String? { pair.ladder.floor(level: level ?? current) }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                    PlacementLevelGrid(selected: level ?? current) { level = $0 }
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
                                 confirm: BarAction("placement.apply", .done) {
                                     if floor == nil { apply(nil) } else { checking = true }
                                 })
        }
        .placementCheck(isPresented: $checking, pair: pair, floor: floor, languageName: languageName,
                        onSkip: { apply(floor) }, onDone: apply)
        .tint(Theme.colors.accent)
        .presentationDetents([.medium, .large])
    }

    private func apply(_ throughArea: String?) {
        onApply(throughArea)
        dismiss()
    }
}
