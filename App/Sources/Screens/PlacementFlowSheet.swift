import SwiftUI
import SprossKern

/// What committing a level runs, wherever a level is asked — setup, a language with no box yet, the settings row —
/// in kern's order (`PlacementFlow`): the check, each word asked on the session's own card, then the areas to start with.
/// One sheet across both: Cancel commits nothing, Skip keeps the level, and Done on the areas hands over the draft's pick.
/// `box` is the box the pick lands in, nil for one not opened yet.
struct PlacementFlowSheet: View {
    let pair: PlacementPair
    let box: BoxState?
    let languageName: String
    @Binding var draft: PlacementDraft
    let onDone: (PlacementPick) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var step: PlacementStep?
    /// The check as it ended, which the areas open on.
    @State private var checked: PlacementCheckStep?
    @State private var run: PlacementCheckRun?

    private var flow: PlacementFlow { PlacementFlow(ladder: pair.ladder, box: box) }

    var body: some View {
        NavigationStack {
            Group {
                switch step {
                case .check:
                    if let run {
                        PlacementCheckTurns(run: run, floor: draft.checkFloor(on: pair.ladder), target: pair.target,
                                            languageName: languageName, onSkip: { settle(draft.throughArea) }) { ended in
                            draft.checked(through: ended.check.throughArea, answers: ended.check.answers, on: pair.ladder)
                            checked = ended
                            settle(ended.check.throughArea)
                        }
                    }
                case .areas:
                    PlacementAreaList(pair: pair, areas: flow.startAreas(throughArea: draft.throughArea),
                                      selected: draft.startAreas, result: resultLine) { draft.toggleStart($0) }
                case nil:
                    EmptyView()
                }
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: step == .areas ? BarAction("common.done", .done) { finish() } : nil)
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

    private var title: Text {
        step == .areas ? Text("placement.shelf.pick") : Text("placement.check.title")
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

/// The check's words, each a typed produce turn on the review's own card and answer area
/// (`questionPage`, `QuestionCardView` at `.review`, `AnswerArea`): the same face, field, verdict ink and reveal as a round,
/// with the verdict standing on the card before the next word.
/// A miss reveals the answer and goes on with Next, asking no retype (kern's `TurnState.retypeAsked`).
/// Where it differs it says so here:
/// a turn's end hands the walk the answer (`PlacementCheckRun.answered`), booked only once the level is committed —
/// no round bar and no summary, and no voice, since the language may have no box or voice yet.
struct PlacementCheckTurns: View, QuestionDriving {
    let run: PlacementCheckRun
    let floor: String?
    let target: String
    let languageName: String
    let onSkip: () -> Void
    let onFinished: (PlacementCheckStep) -> Void

    @State private var step: PlacementCheckStep?
    @State private var turn: TurnState?
    @State private var input = ""
    @State var autoAdvance: Task<Void, Never>?
    @State var reader = Reader()
    @FocusState private var answerFocused: Bool
    @State private var focusRetry: Task<Void, Never>?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.locale) private var locale

    var body: some View {
        questionPage { question in
            QuestionCardView(question: question, surface: .review)
        } area: { controls in
            AnswerArea(driver: self, controls: controls, placeholder: placeholder, focus: $answerFocused,
                       nextLocale: LanguageChoices.shared.hasChrome(language: target) ? Locale(identifier: target) : nil)
            Button("placement.check.skip", action: onSkip)
                .font(Theme.typography.subheadline)
                .padding(.top, Theme.spacing.sm)
        }
        .padding(.horizontal, Theme.spacing.lg)
        .task {
            guard step == nil else { return }
            begin(run.open(floor: floor, seed: Int64.random(in: .min ... .max), nowEpochMillis: Date().epochMillis))
        }
        .onDisappear {
            autoAdvance?.cancel()
            focusRetry?.cancel()
        }
    }

    private var placeholder: String {
        String(format: ChromeStrings.string("session.answer.placeholder %@", locale: locale), languageName)
    }

    // MARK: - QuestionDriving

    var question: Question? { turn?.question }

    var controls: AnswerControls? { turn?.controls }

    /// The check says nothing aloud.
    var reading: Reading? { nil }

    var voiceModel: AppModel? { nil }

    var answerText: Binding<String> { $input }

    var answerActions: AnswerActions {
        AnswerActions(
            submit: { if let turn { dispatch(turn.enterIntent(field: input)) } },
            type: { dispatch(TurnIntent.InputChanged(text: $0)) },
            confirm: { dispatch(TurnIntent.ConfirmPending.shared) },
            giveUp: { dispatch(TurnIntent.GiveUp.shared) },
            fieldAppeared: { AnswerFocus.claim($answerFocused, retry: &focusRetry) })
    }

    func releaseFocus() {
        focusRetry?.cancel()
        answerFocused = false
    }

    // MARK: - Driving the turn

    private func dispatch(_ intent: TurnIntent) {
        guard let current = turn, let step else { return }
        let reduction = run.machine.reduce(state: current, intent: intent, nowEpochMillis: Date().epochMillis)
        withAnimation { turn = reduction.state }
        for effect in reduction.effects {
            switch onEnum(of: effect) {
            case .answer:
                // why: the walk takes the answer, booked once the level is committed, and the next word's turn begins.
                autoAdvance?.cancel()
                let next = run.answered(step: step, turn: reduction.state, fieldText: input,
                                        nowEpochMillis: Date().epochMillis)
                withAnimation(reduceMotion ? .cardFlipReduced : .cardFlip) { begin(next) }
                if next.finished { onFinished(next) }
                return
            case .cued(let cued):
                carryOut(cued.cue) { dispatch(TurnIntent.AdvanceElapsed.shared) }
            case .primeField(let primed):
                input = primed.text
            }
        }
    }

    private func begin(_ next: PlacementCheckStep) {
        input = ""
        step = next
        turn = next.turn
    }
}

extension View {
    /// The flow a committed level runs (`PlacementFlowSheet`), presented while `isPresented` holds;
    /// `onDone` gets the pick once the sheet has left.
    func placementFlow(isPresented: Binding<Bool>, pair: PlacementPair?, box: BoxState? = nil, languageName: String,
                       draft: Binding<PlacementDraft>, onDone: @escaping (PlacementPick) -> Void) -> some View {
        modifier(PlacementFlowPresenter(isPresented: isPresented, pair: pair, box: box, languageName: languageName,
                                        draft: draft, onDone: onDone))
    }
}

private struct PlacementFlowPresenter: ViewModifier {
    @Binding var isPresented: Bool
    let pair: PlacementPair?
    let box: BoxState?
    let languageName: String
    @Binding var draft: PlacementDraft
    let onDone: (PlacementPick) -> Void

    @Environment(\.locale) private var locale
    /// The pick the flow ended with, handed on once its sheet is gone.
    @State private var picked: PlacementPick?

    func body(content: Content) -> some View {
        // why: the outcome may dismiss the presenting sheet too, which must wait until the flow's own sheet has left.
        content.paneSheet(isPresented: $isPresented, onDismiss: {
            if let picked { onDone(picked) }
            picked = nil
        }) {
            if let pair {
                PlacementFlowSheet(pair: pair, box: box, languageName: languageName, draft: $draft) { picked = $0 }
                    .environment(\.locale, locale)
            }
        }
    }
}
