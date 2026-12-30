import SwiftUI
import SprossKern

/// A card caught mid-turn for its report sheet: the word, and the answer the report
/// travels with, taken as the menu was tapped.
private struct ReportedCard: Identifiable {
    let card: Card
    let input: String
    var id: String { card.id }
}

/// Which card stands, and after how many answers — a turn begins when either moves.
private struct CardDeal: Equatable {
    let card: String?
    let answered: Int
}

/// What a placement check hands to `SessionView`: the pair and walk to drive,
/// plus the callbacks when the learner skips, closes, or finishes the check.
struct PlacementCheckSession {
    let pair: PlacementPair
    let run: PlacementCheckRun
    let floor: String?
    let coached: Bool
    let onClose: (PlacementCheckStep?) -> Void
    let onFinished: (PlacementCheckStep) -> Void
}

/// What `SessionView` is driving: a review round on the box, or a placement check before one.
enum SessionMode {
    case review(AppModel)
    case placementCheck(PlacementCheckSession)
}

/// Full-screen session. The role a card is SHOWN in comes from Kern per
/// card + log count (one schedule, alternating presentation):
/// PRODUCE prompts the source side and grades typed target input
/// ("Aufdecken" without typing falls back to self-grading);
/// RECOGNIZE prompts one rotated target form and is reveal + self-grade
/// only — never typed, bar the first exposure's write-it-out.
/// Presented as a full-screen cover.
///
/// What an answer is WORTH, which beat it earns and what a miss opens is kern's
/// `TurnMachine`: every event becomes a `TurnIntent`, and what comes back is the
/// whole next state plus the only side effects this screen takes.
struct SessionView: View, LanguageNaming, QuestionDriving {
    let mode: SessionMode

    init(model: AppModel) { mode = .review(model) }
    init(check: PlacementCheckSession) { mode = .placementCheck(check) }

    /// The turn under way, whole: where the answer stands, what the card
    /// shows, and which write-out it still owes. Nil only with no card up.
    // why: internal, not private — SessionView+Turn/Produce/Copy/Audio
    // (file-size splits) drive and render this same turn from their extensions.
    @State var turn: TurnState?
    /// Rebuilt with each turn: the grader snapshots the join, so a card that
    /// arrives after the box moved is graded against the box standing now.
    // why: internal, not private — SessionView+Turn owns the reduce loop that
    // builds and reads it.
    @State var machine: TurnMachine?
    /// Where a placement check stands; nil in review mode or before the check opens.
    @State var checkStep: PlacementCheckStep?
    /// Whether a coached placement check still owes its one rules aside.
    @State var checkRulesOwed = true
    /// The learner's TEXT stays platform-owned — kern is handed it in intents
    /// and may prime it, but never holds it. Only ever one field is mounted,
    /// so the answer and the write-out keep their own.
    @State var input = ""
    @State var copyInput = ""
    @State var autoAdvance: Task<Void, Never>?
    /// The choice turn's recall pause, until it shows the options.
    @State var recallPause: Task<Void, Never>?
    /// Says the card's prompt and its answer, and is what the advance beat waits out.
    @State var reader = Reader()
    /// The card whose report sheet is up, with the answer as it stood when the
    /// menu was tapped — the field itself has moved on by the time it presents.
    @State private var reporting: ReportedCard?
    /// The rules sheet section the card's plural line opened, while its sheet is up.
    @State private var rulesOpen: RulesAnchor?
    /// Whether this card carries the round's one rules aside — it keeps it until it leaves.
    // why: internal, not private — `beginTurn` (SessionView+Turn) clears it with each card.
    @State var rulesAsideHere = false
    /// The conversation offer taken from the completion screen (`BriefingSheet`).
    @State private var briefing = false
    /// Owned here (not in AnswerInputView) so whichever field is on screen —
    /// the answer field or the write-out step's — takes focus the moment it
    /// mounts. Only ever one of them is mounted at a time.
    @FocusState var answerFocused: Bool
    @State var focusRetry: Task<Void, Never>?
    // why: internal, not private — the card flip is animated from both here and
    // the commit in SessionView+Turn.
    @Environment(\.accessibilityReduceMotion) var reduceMotion
    @Environment(\.locale) var locale
    var namingCatalog: Catalog? {
        switch mode {
        case .review(let model): model.catalog
        case .placementCheck(let check): check.pair.catalog
        }
    }

    var body: some View {
        Group {
            switch mode {
            case .review(let model):
                if model.sessionCompleted, let summary = model.sessionSummary {
                    SessionSummaryView(parts: summary.parts,
                                          grownArea: summary.shownTree,
                                          garden: model.garden,
                                          grownAreaLabel: summary.shownTree.map {
                                              "\(model.areaEmoji($0.after.area)) \(model.areaTitle($0.after.area))"
                                          } ?? "",
                                          headline: summary.headline,
                                          canPracticeMore: model.canPracticeMore,
                                          restSuggested: summary.restSuggested,
                                          onTalk: model.hasBriefing ? { briefing = true } : nil,
                                          onPractice: { model.continueEndless() },
                                          onDone: { model.closeSession() })
                } else {
                    SessionScaffold.running(endless: model.sessionEndless,
                                            position: model.sessionPosition,
                                            total: max(model.sessionTotal, 1),
                                            outcomes: model.sessionSegments,
                                            showsMuteButton: true,
                                            onClose: { model.closeSession() }) {
                        scaffoldContent(model)
                    }
                }
            case .placementCheck(let check):
                let outcomes = checkStep?.outcomes ?? []
                let remaining = Int(checkStep?.remainingWords ?? 1)
                SessionScaffold.running(endless: false,
                                        position: outcomes.count + 1,
                                        total: max(outcomes.count + remaining, 1),
                                        outcomes: outcomes,
                                        showsMuteButton: false,
                                        status: AnyView(checkHeader),
                                        onClose: { check.onClose(checkStep) }) {
                    cardContent(card: nil)
                }
            }
        }
        // why: on the Group rather than on the scaffold's content — the offer it
        // answers stands on the completion screen, which is the other branch.
        .paneSheet(isPresented: $briefing) {
            if let model = reviewModel {
                BriefingSheet(model: model).environment(\.locale, locale)
            }
        }
        // why: the order is normative — reset stops whatever is sounding and
        // clears the one-shot guard, focus lands before anything is played,
        // and only then does the new card speak. Autoplay placed ahead of the
        // reset would be killed by it on the same frame.
        .onChange(of: dealt) { _, _ in
            resetCardState()
            // why: a field carried over from the previous card is not
            // re-mounted, so nothing else would re-assert focus for it.
            focusAnswerField()
            readAloud()
        }
        .onChange(of: turn?.settled ?? false) { _, _ in readAloud() }
        .onAppear {
            // why: the card-change hook does not see the FIRST card, so the
            // first turn (and with it the recall clock) begins here.
            ensureTurn()
            // why: loads the chimes here, where nothing is typed.
            Sound.warmUp()
            readAloud()
        }
        .onDisappear {
            autoAdvance?.cancel()
            recallPause?.cancel()
            focusRetry?.cancel()
            reader.hush()
        }
        #if DEBUG
        // UI-test hooks: `-uitest-reveal 1` shows the first card revealed,
        // `-uitest-sound 1` plays each feedback sound with a console probe,
        // `-uitest-pronounce <form>` says one form and prints which branch said it.
        .onAppear {
            guard reviewModel != nil else { return }
            let defaults = UserDefaults.standard
            if defaults.bool(forKey: "uitest-reveal") {
                // why: the card opens the way a miss opens it — a wrong pick on tiles, a blank check in a field.
                if let choices = ensureTurn()?.choices, let wrong = choices.options.first(where: { $0 != choices.answer }) {
                    dispatch(TurnIntent.ShowOptions.shared)
                    dispatch(TurnIntent.Choose(option: wrong))
                } else {
                    dispatch(TurnIntent.Submit(text: ""))
                }
            }
            if defaults.bool(forKey: "uitest-sound") {
                Sound.uitestProbe()
            }
            if let form = defaults.string(forKey: "uitest-pronounce") {
                uitestPronounce(form)
            }
        }
        #endif
    }

    /// The card on screen and the answers booked before it — what begins a turn.
    /// The count tells a card dealt again straight after itself from the one it follows.
    private var dealt: CardDeal {
        guard let model = reviewModel else { return CardDeal(card: nil, answered: 0) }
        return CardDeal(card: model.currentCardId, answered: model.sessionSegments.count)
    }

    var screenReaderOn: Bool { AutoAdvance.screenReaderOn }

    private var checkHeader: some View {
        VStack(spacing: Theme.spacing.xs) {
            Text("placement.check.title")
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textPrimary)
                .accessibilityAddTraits(.isHeader)
            Text("placement.check.subtitle")
                .font(Theme.typography.subheadline)
                .foregroundStyle(Theme.colors.textSecondary)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
    }

    @ViewBuilder
    private func scaffoldContent(_ model: AppModel) -> some View {
        if let card = model.currentCard {
            cardContent(card: card)
        } else if let board = model.boardCardIds {
            PairsBoardView(model: model, cardIDs: board)
                // why: a fresh board deals afresh, never inheriting the last one's taps.
                .id(board)
        } else {
            ProgressView()
                .tint(Theme.colors.accent)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    // MARK: - Card + controls

    private func cardContent(card: Card?) -> some View {
        questionPage { question in
            // why: the input, the button and the keyboard share this
            // screen with the card — the picture goes beside the words.
            QuestionCardView(question: question, surface: .review, voice: reviewModel?.cardVoice ?? .silent,
                             openRules: rulesAnchor.map { anchor in { rulesOpen = RulesAnchor(id: anchor) } },
                             openGenderRules: genderRulesAnchor.map { anchor in { rulesOpen = RulesAnchor(id: anchor) } })
                // why: only once the answer is out — before it, the learner has
                // not seen the translation they would be reporting, and a menu
                // over the prompt is a menu over a question. A typo's hold counts:
                // its correction stands even though the card never expands.
                .contextMenu { if let card, let model = reviewModel, answerOut { cardMenu(card, model: model) } }
        } area: { controls in
            if let line = Coaching.shared.promptLine(coaching: coachActive, role: turn?.role,
                                                     revealed: revealed,
                                                     linksRules: rulesAnchor != nil || genderRulesAnchor != nil,
                                                     rulesOwed: coachRulesOwed || rulesAsideHere) {
                Text(SessionCoach.key(line)).pauseLine()
                    // why: the rules aside shows on one card a round — the first to carry it spends it and keeps it.
                    .task(id: line) {
                        if line == .rules {
                            rulesAsideHere = true
                            spendCoachRulesOwed()
                        }
                    }
            }
            answerArea(controls)
        }
        .paneSheet(item: $reporting) { reported in
            if let model = reviewModel {
                ReportIssueSheet(model: model, card: reported.card, learnerInput: reported.input)
                    .environment(\.locale, locale)
            }
        }
        .paneSheet(item: $rulesOpen) { open in
            if let target = targetLanguage,
               let sections = namingCatalog?.rulesSheet(learned: target, reader: sourceLanguage) {
                let name = LanguageNames.display(target, catalog: namingCatalog)
                RulesSheetCover(title: Text("rules.title \(name)"), sections: sections, anchor: open.id)
                    .environment(\.locale, locale)
            }
        }
    }

    /// The rules sheet section the card's plural line opens; nil where the learned language's sheet has none.
    private var rulesAnchor: String? {
        guard let closing = question?.closing, let target = targetLanguage else { return nil }
        return namingCatalog?.rulesSection(learned: target, reader: sourceLanguage, plural: closing.plural,
                                            nounClass: closing.nounClass)
    }

    private var genderRulesAnchor: String? {
        guard let question, let target = targetLanguage,
              question.prompt.elidedGender != nil || question.answer.elidedGender != nil else { return nil }
        return namingCatalog?.elidedGenderRulesSection(learned: target, reader: sourceLanguage)
    }

    /// The two things a learner can say about the word in front of them, and they
    /// are unrelated: one is about the CATALOG being wrong, the other about this
    /// word not being worth their time. Neither implies the other, so neither is a
    /// step in the other's flow.
    @ViewBuilder
    private func cardMenu(_ card: Card, model: AppModel) -> some View {
        if !model.isReportable(card.id) {
            EmptyView()
        } else if model.reportedIssue(for: card.id) == nil {
            Button("report.action", systemImage: "exclamationmark.bubble") {
                // why: the field moves on — the turn primes it past a refused answer and
                // empties it as the card advances — so the answer is taken NOW and
                // carried into the sheet.
                reporting = ReportedCard(card: card, input: answerForReport)
            }
        } else {
            // Reopening, not withdrawing: the form carries the drop, and a learner
            // with more to say should not have to withdraw the report to say it.
            Button("report.edit", systemImage: "text.bubble") {
                reporting = ReportedCard(card: card, input: answerForReport)
            }
        }
        Button("box.card.suspend", systemImage: "moon.zzz") {
            // why: the round moves on with it — being made to rate a word one has just
            // said should never be asked again is the exact busywork this removes.
            withAnimation(reduceMotion ? .cardFlipReduced : .cardFlip) {
                model.suspendCurrentCard()
            }
        }
    }

    /// It matters here for the step "Unbekannt" opens: the write-it-out field
    /// mounts in the same frame as the request (`AnswerFocus`).
    func focusAnswerField() {
        AnswerFocus.claim($answerFocused, retry: &focusRetry)
    }

    // The controls under the card live in SessionView+Answer.swift; the turn
    // they drive — dispatch, kern's effects, and what the screen reads off the
    // result — is SessionView+Turn.swift.
}
