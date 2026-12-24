import SwiftUI
import SprossKern

/// What a question screen is driven through, the review session and every drill alike:
/// kern's question, the controls under it and what it says aloud, the learner's text,
/// and the intents the answer area hands back. `SessionView` and `DrillRunning` adopt it,
/// and a screen's body is `questionPage` — the card on its stage, the answer area under it.
///
/// Only what both drive the same way stands here. A review's write-out text and rating,
/// a drill's pause, Sprosse and close, and when each screen claims the keyboard
/// stay with the screen that has them. The Android twin is `QuestionDriver`.
@MainActor
protocol QuestionDriving {
    /// The question on screen; nil while there is none to ask.
    var question: Question? { get }
    /// What stands under it — kern's call.
    var controls: AnswerControls? { get }
    /// What the question says aloud, and when.
    var reading: Reading? { get }
    /// The text in the field the slot asks for.
    var answerText: Binding<String> { get }
    /// Where each control under the card hands its tap — the intents put to kern.
    var answerActions: AnswerActions { get }
    /// What says the question and its answer, and what an armed beat waits on
    /// while the answer sounds.
    var reader: Reader { get }
    /// Where the voice looks an answer up; nil in a preview, which says nothing.
    var voiceModel: AppModel? { get }
    /// The beat kern armed, until it fires or is canceled.
    var autoAdvance: Task<Void, Never>? { get nonmutating set }
    /// Dropping the keyboard for a pause that waits for a tap.
    func releaseFocus()
    /// The pace mark a right answer wears; nil where the question is not timed.
    var pace: Pace? { get }
    /// The prompt's autoplay ended, or never sounded.
    func promptHeard()
}

extension QuestionDriving {

    var pace: Pace? { nil }

    func promptHeard() {}

    /// Says whatever of the reading has not been said yet; the reader fires each side once.
    func readAloud() {
        reader.follow(reading, model: voiceModel, promptHeard: promptHeard)
    }

    /// Arms kern's beat. AutoAdvance skips the timer under a screen reader — it truncates
    /// the correctness announcement and moves the screen under the user — and the controls
    /// show the confirm tap there instead.
    func armAdvance(_ beat: AdvanceBeat, then advance: @escaping @MainActor () -> Void) {
        // why: the beat also waits out the answer being said, or the next question's
        // silence would cut the word off.
        AutoAdvance.schedule(beat, &autoAdvance, holding: { await reader.saidAnswer() },
                             action: advance)
    }

    /// What kern's cue becomes on this device, the review turn's and every drill's alike —
    /// the list Android's `CueActs` carries out. `advance` is what the armed beat fires.
    func carryOut(_ cue: Cue, advance: @escaping @MainActor () -> Void) {
        switch onEnum(of: cue) {
        case .armAdvance(let arm):
            armAdvance(arm.beat, then: advance)
        case .cancelAdvance:
            autoAdvance?.cancel()
        case .tone(let tone):
            Sound.play(tone.kind)
        case .releaseFocus:
            releaseFocus()
        }
    }

    /// The question screen's body: the card on the stage that flips between questions,
    /// and the answer area under it, in one scrolling column.
    func questionPage<Card: View, Area: View>(
        spacing: CGFloat = Theme.spacing.md,
        @ViewBuilder card: @escaping (Question) -> Card,
        @ViewBuilder area: (AnswerControls) -> Area
    ) -> some View {
        ScrollView {
            VStack(spacing: spacing) {
                if let question, let controls {
                    QuestionStage(key: question.key) { card(question) }
                    area(controls)
                }
            }
            .padding(.bottom, Theme.spacing.lg)
            // why: the scroll view clips its content, and a turning card's near edge
            // reaches above the card — the room keeps the flip whole.
            .padding(.top, Theme.spacing.xl)
        }
        // why: most of that room reaches up into the gap under the top bar,
        // so the card stands nearly where it did.
        .padding(.top, -Theme.spacing.lg)
        .scrollBounceBehavior(.basedOnSize)
        // why: the screen's margin sits outside the scroll view, so the field's pop, shake and glow
        // reached past its edge and were cut. The clip is lifted sideways only: scrolled content still
        // stops at the top and bottom of the page rather than running over the bar.
        .scrollClipDisabled()
        .mask { Rectangle().padding(.horizontal, -Theme.spacing.lg * 2) }
        // why: a tap on the card or a tile must not drop the keyboard the answer is typed on.
        .scrollDismissesKeyboard(.never)
    }
}

extension AnswerArea {
    /// The answer area over a driver: its text and its intents, under `controls`.
    init(driver: some QuestionDriving, controls: AnswerControls, placeholder: String = "",
         focus: FocusState<Bool>.Binding? = nil, correctionVoice: Voice? = nil,
         nextLocale: Locale?, caption: LocalizedStringKey? = nil, languageHint: String? = nil,
         @ViewBuilder tiles: @escaping (_ options: [String], _ answer: String) -> Tiles) {
        self.init(controls: controls, text: driver.answerText, placeholder: placeholder,
                  focus: focus, correctionVoice: correctionVoice, nextLocale: nextLocale,
                  caption: caption, languageHint: languageHint, pace: driver.pace?.mark, actions: driver.answerActions, tiles: tiles)
    }
}

extension AnswerArea where Tiles == EmptyView {
    init(driver: some QuestionDriving, controls: AnswerControls, placeholder: String = "",
         focus: FocusState<Bool>.Binding? = nil, correctionVoice: Voice? = nil,
         nextLocale: Locale?, caption: LocalizedStringKey? = nil) {
        self.init(driver: driver, controls: controls, placeholder: placeholder, focus: focus,
                  correctionVoice: correctionVoice, nextLocale: nextLocale, caption: caption,
                  tiles: { _, _ in EmptyView() })
    }
}
