import SwiftUI
import SprossKern

/// A learning language picked in settings that this device holds no box for:
/// how much of it the learner knows, asked before the switch. Cancel switches nothing.
struct PlacementStartSheet: View {
    let model: AppModel
    let source: String
    let target: String
    let onStart: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var draft = PlacementDraft()
    @State private var pair: PlacementPair?

    var body: some View {
        NavigationStack {
            ScrollView {
                PlacementSection(pair: pair, languageName: LanguageNames.inSentence(target, source: source, catalog: model.catalog),
                                 draft: $draft)
                    .barAwarePadding(Theme.spacing.xl)
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: BarAction("placement.start", .start, enabled: pair != nil) {
                                     onStart(draft.pick(on: pair?.ladder))
                                     dismiss()
                                 })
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
}

/// Settings' level row: the level the box was placed at and the words that placed, or that none was chosen.
/// Tapping it adjusts the placement (`AppModel.adjustPlacement`).
struct PlacementSettingsRow: View {
    let model: AppModel

    /// The current box's ladder, built once per join.
    @State private var ladder: PlacementLadder?
    @State private var adjusting = false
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
            guard let box = model.box else { return }
            ladder = await Task.detached { PlacementLadder(cards: Array(box.cards.values)) }.value
        }
        .paneSheet(isPresented: $adjusting) {
            if let ladder {
                PlacementAdjustSheet(current: ladder.level(throughArea: model.box?.placement?.throughArea)) { level in
                    model.adjustPlacement(throughArea: ladder.floor(level: level))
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

/// Moving an existing box to another level: raising adds words, lowering takes back placed words nobody answered.
struct PlacementAdjustSheet: View {
    let current: PlacementLevel
    let onApply: (PlacementLevel) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var level: PlacementLevel?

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
                                     onApply(level ?? current)
                                     dismiss()
                                 })
        }
        .tint(Theme.colors.accent)
        .presentationDetents([.medium, .large])
    }
}
