import SwiftUI
import SprossKern

/// What committing a level runs, wherever a level is asked — setup, a language with no box yet, the settings row —
/// in kern's order (`PlacementFlow`): the check, each word asked on the session's own card, then the areas to start with.
/// One cover across both: Cancel commits nothing, Skip keeps the level, and Done on the areas hands over the draft's pick.
/// `box` is the box the pick lands in, nil for one not opened yet.
struct PlacementFlowSheet: View {
    let pair: PlacementPair
    let box: BoxState?
    let languageName: String
    @Binding var draft: PlacementDraft
    var coached: Bool = false
    var doneLabel: LocalizedStringKey = "common.done"
    var doneSymbol: BarSymbol = .done
    let onDone: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var step: PlacementStep?
    /// The check as it ended, which the areas open on.
    @State private var checked: PlacementCheckStep?
    @State private var run: PlacementCheckRun?

    private var flow: PlacementFlow { PlacementFlow(ladder: pair.ladder, box: box) }

    var body: some View {
        Group {
            switch step {
            case .check:
                if let run {
                    SessionView(check: PlacementCheckSession(
                        pair: pair,
                        run: run,
                        floor: draft.checkFloor(on: pair.ladder),
                        languageName: languageName,
                        coached: coached,
                        onClose: { current in
                            if let current, !current.check.answers.isEmpty {
                                draft.checked(through: current.check.throughArea, answers: current.check.answers, on: pair.ladder)
                                checked = current
                                settle(current.check.throughArea)
                            } else {
                                settle(draft.throughArea)
                            }
                        },
                        onFinished: { ended in
                            draft.checked(through: ended.check.throughArea, answers: ended.check.answers, on: pair.ladder)
                            checked = ended
                            settle(ended.check.throughArea)
                        }
                    ))
                }
            case .areas:
                NavigationStack {
                    PlacementAreaList(pair: pair, areas: flow.startAreas(throughArea: draft.throughArea),
                                      selected: draft.startAreas, result: resultLine) { draft.toggleStart($0) }
                        .background(Theme.colors.background.ignoresSafeArea())
                        .navigationTitle("placement.shelf.pick")
                        .navigationBarTitleDisplayMode(.inline)
                        .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                             confirm: BarAction(doneLabel, doneSymbol) { finish() })
                }
            case nil:
                Theme.colors.background.ignoresSafeArea()
            }
        }
        .tint(Theme.colors.accent)
        .task {
            guard run == nil, let target = pair.catalog.languages[pair.target],
                  let source = pair.catalog.languages[pair.source] else { return }
            run = PlacementCheckRun(cards: pair.cards, target: target, source: source)
            step = flow.afterLevel(level: draft.level)
            // why: a level with nothing left to ask hands its pick over at once.
            if step == nil { finish() }
        }
    }

    /// What the check ended on, over the areas.
    private var resultLine: Text? {
        guard let checked, let run else { return nil }
        guard let through = checked.check.throughArea else { return Text("placement.check.resultNone") }
        let area = pair.naming.title(area: through)
        let words = run.wordsThrough(step: checked).counted(locale)
        return checked.check.capped
            ? Text("placement.check.resultCapped \(area) \(words)")
            : Text("placement.check.result \(area) \(words)")
    }

    @Environment(\.locale) private var locale

    private func settle(_ throughArea: String?) {
        withAnimation {
            step = flow.afterCheck(throughArea: throughArea)
        }
        if step == nil { finish() }
    }

    private func finish() {
        onDone(draft.pick(on: pair.ladder))
        dismiss()
    }
}

extension View {
    /// The flow a committed level runs (`PlacementFlowSheet`), presented while `isPresented` holds;
    /// `onDone` gets the pick once the cover has left.
    func placementFlow(isPresented: Binding<Bool>, pair: PlacementPair?, box: BoxState? = nil, languageName: String,
                       draft: Binding<PlacementDraft>, coached: Bool = false,
                       doneLabel: LocalizedStringKey = "common.done", doneSymbol: BarSymbol = .done,
                       onDone: @escaping (PlacementPick) -> Void) -> some View {
        modifier(PlacementFlowPresenter(isPresented: isPresented, pair: pair, box: box, languageName: languageName,
                                        draft: draft, coached: coached, doneLabel: doneLabel, doneSymbol: doneSymbol,
                                        onDone: onDone))
    }
}

private struct PlacementFlowPresenter: ViewModifier {
    @Binding var isPresented: Bool
    let pair: PlacementPair?
    let box: BoxState?
    let languageName: String
    @Binding var draft: PlacementDraft
    let coached: Bool
    let doneLabel: LocalizedStringKey
    let doneSymbol: BarSymbol
    let onDone: (PlacementPick) -> Void

    @Environment(\.locale) private var locale
    /// The pick the flow ended with, handed on once its cover is gone.
    @State private var picked: PlacementPick?

    func body(content: Content) -> some View {
        // why: the outcome may dismiss the presenting sheet too, which must wait until the flow's own cover has left.
        content.fullScreenCover(isPresented: $isPresented, onDismiss: {
            if let picked { onDone(picked) }
            picked = nil
        }) {
            if let pair {
                PlacementFlowSheet(pair: pair, box: box, languageName: languageName, draft: $draft,
                                   coached: coached, doneLabel: doneLabel, doneSymbol: doneSymbol) { picked = $0 }
                    .environment(\.locale, locale)
                    .measuresWindowPanes()
            }
        }
    }
}
