import SwiftUI
import SprossKern

/// What stands under the review card: kern's `TurnState.controls` on the shared `AnswerArea`.
/// Every tap and keystroke here is a `TurnIntent` — what each one is worth, and which beat it
/// earns, is `TurnMachine`'s. Split out purely for file size.
extension SessionView {

    /// The answer field and the write-out keep their own text; only one is ever mounted.
    /// Each field claims focus from its own appearance: a request made before the field
    /// is on screen lands on nothing.
    func answerArea(_ controls: AnswerControls) -> some View {
        AnswerArea(driver: self, controls: controls,
                   placeholder: writing ? copyPlaceholder : inputPlaceholder,
                   focus: $answerFocused,
                   correctionVoice: reviewModel == nil ? nil : .init(pronounce: { correctionSpeaker($0) },
                                                                     isPlaying: { correctionIsPlaying($0) }),
                   nextLocale: targetChromeLocale,
                   caption: Coaching.shared.controlsLine(coaching: coachActive, writing: writing)
                       .map(SessionCoach.key),
                   languageHint: turn.map { String(format: ChromeStrings.string("session.retype.language %@", locale: locale),
                                                   languageName($0.card.target.lang)) }) { options, answer in
            choiceTiles(options, answer: answer)
        }
    }

    /// The choice turn's tiles, face down for the recall pause; what each pick earns is kern's.
    private func choiceTiles(_ options: [String], answer: String) -> some View {
        ChoiceGrid(options: options, answer: answer, chosen: turn?.tilesChosen, pace: turn?.pace?.mark,
                        font: { _ in Theme.typography.headline },
                        held: turn?.optionsHeld ?? false,
                        showOptions: { dispatch(TurnIntent.ShowOptions.shared) },
                        wraps: true,
                        pick: { dispatch(TurnIntent.Choose(option: $0)) })
    }

    var pace: Pace? { turn?.pace }

    func promptHeard() { dispatch(TurnIntent.PromptHeard.shared) }

    /// The write-out step stands: its field, not the answer's, is the one on screen.
    private var writing: Bool { turn?.copyStep != nil }

    var answerText: Binding<String> { writing ? $copyInput : $input }

    var answerActions: AnswerActions {
        let writing = writing
        return AnswerActions(
            submit: { writing ? dispatch(TurnIntent.CopySubmit(text: copyInput)) : submitFromField() },
            type: { dispatch(TurnIntent.InputChanged(text: $0)) },
            confirm: { dispatch(TurnIntent.ConfirmPending.shared) },
            // why: giving up on a retype ends the card — that field already is the one
            // write-out the word gets, so nothing hands it a second.
            giveUp: { dispatch(writing ? TurnIntent.SkipCopy.shared : TurnIntent.GiveUp.shared) },
            cantListen: {
                dispatch(TurnIntent.ShowPromptText.shared)
                reviewModel?.cannotListen()
            },
            fieldAppeared: { focusAnswerField() })
    }

    private func submitFromField() {
        guard let current = ensureTurn() else { return }
        dispatch(current.enterIntent(field: input))
    }

    /// The language the field asks for, named. Kern's answer side decides which
    /// one that is — the meaning on a card asked by ear, the target everywhere
    /// else — and this placeholder is the one place the learner is told.
    private var inputPlaceholder: String {
        if let check = checkSession {
            return String(format: ChromeStrings.string("session.answer.placeholder %@", locale: locale),
                          check.languageName)
        }
        guard let lang = turn?.answerLang ?? targetLanguage else { return "" }
        return answerPlaceholder(lang)
    }

    /// The write-out's field: only the TARGET language is ever copied, so it asks for it by name.
    /// Which misses ask for a write-out and when it lets go are kern's (`TurnWriteOut`).
    private var copyPlaceholder: String {
        guard let target = targetLanguage else { return "" }
        let name = LanguageNames.display(target, catalog: namingCatalog)
        return String(format: ChromeStrings.string("session.copy.placeholder %@", locale: locale), name)
    }

    /// The speaker beside a correction — none where the card was asked by ear:
    /// what it owes back is then a SOURCE word, and the target voice would read
    /// a German word in Swahili.
    private func correctionSpeaker(_ form: String) -> (() -> Void)? {
        answerIsMeaning ? nil : pronounceAction(for: form)
    }

    private func correctionIsPlaying(_ form: String) -> Bool {
        answerIsMeaning ? false : isPronouncing(form)
    }
}

extension TurnState {
    /// Enter in the answer field. Which intent it IS depends on what the field
    /// currently stands for — kern grades each of the three differently, and
    /// only the platform knows which one is on screen.
    func enterIntent(field: String) -> TurnIntent {
        if retryApproved {
            // why: the retype already stands — Enter only skips the beat the
            // timer is waiting out, it does not re-grade it.
            return TurnIntent.ConfirmPending.shared
        }
        if feedback is TurnFeedbackRevealed {
            // why: a hardware keyboard still needs a way to give up
            // without finishing the retype.
            return TurnIntent.GiveUp.shared
        }
        return TurnIntent.Submit(text: field)
    }
}
