import SwiftUI
import SprossKern

/// The quick check (`PlacementCheck`) a committed level runs first: the meaning on screen, the learning language's word typed back,
/// shelf by shelf around the level's floor. Every rule and the grading are kern's; this shows the state and hands the text in.
/// Cancel commits nothing, Skip keeps the chosen level, Done hands back where the check reached.
struct PlacementCheckSheet: View {
    let pair: PlacementPair
    /// The chosen level's floor, the baseline the check refines.
    let floor: String?
    let languageName: String
    let onSkip: () -> Void
    let onDone: (String?) -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.locale) private var locale
    @State private var check: PlacementCheck?
    @State private var state: PlacementCheckState?
    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                    if let state {
                        verdict(state.verdict)
                        if let probe = state.probe {
                            question(probe)
                        } else {
                            result(state)
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .barAwarePadding(Theme.spacing.xl)
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationTitle("placement.check.title")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: BarAction("common.done", .done, enabled: state?.finished == true) { finish() })
        }
        .tint(Theme.colors.accent)
        .task {
            guard check == nil, let target = pair.catalog.languages[pair.target],
                  let source = pair.catalog.languages[pair.source] else { return }
            let opened = PlacementCheck(cards: pair.cards, target: target, source: source)
            check = opened
            state = opened.open(floor: floor, seed: Int64.random(in: .min ... .max))
            focused = true
        }
    }

    /// How the word before this one went.
    @ViewBuilder
    private func verdict(_ verdict: PlacementVerdict?) -> some View {
        if let verdict {
            Group {
                if verdict.known {
                    Label("placement.check.known", systemImage: "checkmark.circle.fill")
                        .foregroundStyle(Theme.colors.success)
                } else {
                    Label("placement.check.missed \(verdict.answer)", systemImage: "arrow.uturn.right.circle")
                        .foregroundStyle(Theme.colors.wrong)
                }
            }
            .font(Theme.typography.subheadline)
        }
    }

    private func question(_ probe: PlacementProbe) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
            Text(verbatim: "\(pair.naming.emoji(area: probe.area)) \(pair.naming.title(area: probe.area))")
                .font(Theme.typography.caption)
                .foregroundStyle(Theme.colors.textSecondary)
            HStack(alignment: .firstTextBaseline, spacing: Theme.spacing.sm) {
                if let emoji = probe.emoji { Text(verbatim: emoji) }
                Text(verbatim: probe.prompt)
            }
            .font(Theme.typography.hero)
            .foregroundStyle(Theme.colors.textPrimary)
            .frame(maxWidth: .infinity, alignment: .center)
            .multilineTextAlignment(.center)
            TextField("placement.check.placeholder \(languageName)", text: $text)
                .font(Theme.typography.body)
                .foregroundStyle(Theme.colors.textPrimary)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.next)
                .focused($focused)
                .onSubmit { answer(text) }
                .padding(.vertical, Theme.spacing.sm)
                .padding(.horizontal, Theme.spacing.md)
                .frame(minHeight: 44, alignment: .leading)
                .background(
                    RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                        .fill(Theme.colors.surfaceTint)
                )
            HStack(spacing: Theme.spacing.md) {
                Button { answer("") } label: {
                    Text("session.choice.dontKnow").frame(maxWidth: .infinity)
                }
                .buttonStyle(SoftButtonStyle())
                Button { answer(text) } label: {
                    Text("common.check").frame(maxWidth: .infinity)
                }
                .buttonStyle(PrimaryButtonStyle())
            }
            Button("placement.check.skip") {
                onSkip()
                dismiss()
            }
            .font(Theme.typography.subheadline)
            .frame(maxWidth: .infinity)
        }
    }

    @ViewBuilder
    private func result(_ state: PlacementCheckState) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
            Group {
                if let through = state.throughArea, let check {
                    let area = pair.naming.title(area: through)
                    let words = check.wordsThrough(state: state).counted(locale)
                    if state.capped {
                        Text("placement.check.resultCapped \(area) \(words)")
                    } else {
                        Text("placement.check.result \(area) \(words)")
                    }
                } else {
                    Text("placement.count.none")
                }
            }
            .font(Theme.typography.lead)
            .foregroundStyle(Theme.colors.textPrimary)
            .fixedSize(horizontal: false, vertical: true)
            Button { finish() } label: {
                Text("common.done").frame(maxWidth: .infinity)
            }
            .buttonStyle(PrimaryButtonStyle())
        }
    }

    private func answer(_ typed: String) {
        guard let check, let current = state else { return }
        state = check.answer(state: current, text: typed)
        text = ""
        focused = state?.finished == false
    }

    private func finish() {
        guard let state, state.finished else { return }
        onDone(state.throughArea)
        dismiss()
    }
}

extension View {
    /// The check a level runs before it is committed (`docs/placement.md`), presented while `isPresented` holds:
    /// `onSkip` keeps the chosen level, `onDone` hands over where the check reached.
    func placementCheck(isPresented: Binding<Bool>, pair: PlacementPair?, floor: String?, languageName: String,
                        onSkip: @escaping () -> Void, onDone: @escaping (String?) -> Void) -> some View {
        modifier(PlacementCheckPresenter(isPresented: isPresented, pair: pair, floor: floor, languageName: languageName,
                                         onSkip: onSkip, onDone: onDone))
    }
}

private struct PlacementCheckPresenter: ViewModifier {
    @Binding var isPresented: Bool
    let pair: PlacementPair?
    let floor: String?
    let languageName: String
    let onSkip: () -> Void
    let onDone: (String?) -> Void

    @Environment(\.locale) private var locale
    /// What the check ended with, run once its sheet is gone.
    @State private var outcome: (() -> Void)?

    func body(content: Content) -> some View {
        // why: the outcome may dismiss the presenting sheet too, which must wait until the check's own sheet has left.
        content.paneSheet(isPresented: $isPresented, onDismiss: {
            outcome?()
            outcome = nil
        }) {
            if let pair {
                PlacementCheckSheet(pair: pair, floor: floor, languageName: languageName,
                                    onSkip: { outcome = onSkip }, onDone: { reached in outcome = { onDone(reached) } })
                    .environment(\.locale, locale)
            }
        }
    }
}
