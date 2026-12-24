import SprossKern
import SwiftUI

// MARK: - AnswerInputView
//
// Typed-answer field with inline feedback. The field itself only ever shows
// what the LEARNER typed; its edge, checkmark and correction box are kern's
// `FieldVerdict`, and a clean answer adds a soft glow in its ink.

struct AnswerInputView: View {

    @Binding var text: String
    /// Where kern says the answer stands.
    var feedback: TurnFeedback = TurnFeedbackNeutral.shared
    /// How the field moves (kern's `AnswerControls.fieldMotion`).
    var motion: VerdictMotion = .none
    /// The mark a right answer wears for its pace (kern `AnswerPace.pace`), nil where the answer is not timed.
    var pace: String?
    /// Resolved by the caller — the String Catalog is the one home for it,
    /// so there is no default to fall through to.
    var placeholder: String
    /// Session views own focus so the keyboard is up the moment a card
    /// appears; standalone use falls back to the internal focus state.
    var focus: FocusState<Bool>.Binding?
    /// Overrides the feedback-driven disable (`.revealed` locks by default) —
    /// a produce miss keeps the field open so the learner can retype the
    /// word they just saw revealed.
    var locked: Bool?
    /// How the correction box says the form it is carrying — the box is the one
    /// place that knows which word it shows, so it is the one place that may ask
    /// for a voice for it. Left off where a surface has nothing to say it with.
    var correctionVoice: Voice?
    /// Which keyboard the answer is written on. A question answered with a VALUE
    /// asks for `.numbersAndPunctuation`, which — unlike `.numberPad` — has a
    /// return key as well as the `, . / : -` a time, a decimal or a fraction needs.
    var keyboard: UIKeyboardType = .default
    var onSubmit: () -> Void = {}

    @FocusState private var fallbackFocus: Bool
    @Environment(\.locale) private var locale

    var body: some View {
        VStack(spacing: Theme.spacing.md) {
            // why: a locked, empty field is not an input — it has nothing of the
            // learner's to show and cannot be typed into, so the placeholder and
            // the border were an invitation the field could not honor.
            if !isInert {
                inputField
            }
            if case .almost(let hold) = state {
                correctionBox(shown: hold.shownForm, form: hold.correctForm,
                              caption: LocalizedStringKey(hold.reason.caption))
                    .onAppear { announceCorrection(form: hold.shownForm, reason: hold.reason) }
                    .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
        .animation(.cardReveal, value: state)
    }

    private var state: Skie.Kern.TurnFeedback.__Sealed { onEnum(of: feedback) }

    private var verdict: FieldVerdict { FieldVerdict.companion.of(feedback: feedback) }

    /// Revealed, locked and empty: the card is carrying the answer and there is
    /// nothing of the learner's here to keep on screen.
    private var isInert: Bool {
        isRevealed && (locked ?? true) && text.isBlankAnswer
    }

    // MARK: Input field

    private var inputField: some View {
        HStack(spacing: Theme.spacing.sm) {
            // why: mirrors the checkmark so the answer stays centered under the card
            // when a verdict lands.
            ZStack {
                statusIcon.hidden()
                if let pace {
                    Text(verbatim: pace)
                        .font(.footnote)
                        .accessibilityHidden(true)
                }
            }
            // why: a long answer wraps instead of ending in "…" once the field
            // stops editing, so the learner still sees all they typed.
            TextField(placeholder, text: singleLine, axis: .vertical)
                .lineLimit(1...4)
                .font(Theme.typography.body)
                .multilineTextAlignment(.center)
                .foregroundStyle(Theme.colors.textPrimary)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .keyboardType(keyboard)
                .submitLabel(.done)
                .focused(focus ?? $fallbackFocus)
                .onSubmit(onSubmit)
                // why: on wrong answers Enter/tap must advance the session
                // instead; on correct the field stays enabled so the keyboard
                // does not bounce during the 1.2 s auto-advance.
                .disabled(locked ?? isRevealed)
            statusIcon
        }
        .padding(.horizontal, Theme.spacing.lg)
        .frame(minHeight: 56) // card-parity: the field's own height, not a card reserve
        .background(
            RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous)
                .fill(Theme.colors.surfaceTint)
        )
        .overlay(
            RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous)
                .strokeBorder(feedback is TurnFeedbackNeutral ? .clear : borderColor, lineWidth: 2)
        )
        .shadow(
            color: verdict == .clean ? Color(verdict.ink).opacity(0.35) : .clear,
            radius: 10
        )
        .verdictMotion(motion)
        // why: the amber edge is the only thing marking a reveal, and a color
        // alone says nothing to a screen reader (WCAG 1.4.1). The state is
        // spoken instead of drawn.
        .accessibilityValue(statusValue)
    }

    /// The answer is one line: a return typed into the wrapping field submits
    /// rather than breaking the line.
    private var singleLine: Binding<String> {
        Binding(
            get: { text },
            set: { typed in
                guard typed.contains(where: \.isNewline) else { text = typed; return }
                text = typed.filter { !$0.isNewline }
                onSubmit()
            }
        )
    }

    private var statusValue: Text {
        switch state {
        case .neutral: return Text(verbatim: "")
        case .correct: return Text("a11y.verdict.correct")
        // why: amber is all that separates a near miss from a clean answer, and
        // a color says nothing to a screen reader (WCAG 1.4.1) — spoken as
        // "richtig" it would not even be a downgrade, it would be wrong.
        case .almost: return Text("a11y.verdict.almost")
        case .revealed: return Text("a11y.verdict.notAnswered")
        }
    }

    /// Silent: the field's own value speaks the verdict.
    @ViewBuilder
    private var statusIcon: some View {
        if verdict.check {
            Image(systemName: "checkmark.circle.fill")
                .font(.title3)
                .foregroundStyle(Color(verdict.ink))
                .accessibilityHidden(true)
        }
    }

    private var isRevealed: Bool {
        feedback is TurnFeedbackRevealed
    }

    private var borderColor: Color { Color(verdict.ink) }

    // MARK: Correction box

    /// The form the learner owed, at a size worth reading and with the speaker
    /// that says it. This is the whole point of the box over a subtitle line: a
    /// correction is the one word on screen the learner most needs to take in,
    /// and a 12 pt italic afterthought is not how that lands.
    ///
    /// Leading-aligned, so no mirrored ballast is needed — `SpokenWord`
    /// centers, which is a different problem.
    /// `shown` is what the box reads, `form` what its voice says (`TurnFeedback.Almost`).
    private func correctionBox(shown: String, form: String, caption: LocalizedStringKey) -> some View {
        HStack(spacing: Theme.spacing.md) {
            Image(systemName: "arrow.turn.down.right")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(Color(verdict.ink))
            VStack(alignment: .leading, spacing: Theme.spacing.xs) {
                Text(caption)
                    .font(Theme.typography.caption)
                    .foregroundStyle(Theme.colors.textSecondary)
                Text(shown)
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                    .pronounceAction(correctionVoice?.pronounce(form))
            }
            Spacer(minLength: 0)
            if let correctionVoice, let pronounce = correctionVoice.pronounce(form) {
                SpeakerIcon(size: .small,
                            isPlaying: correctionVoice.isPlaying(form),
                            pronounce: pronounce)
                    .accessibilityHidden(true)
            }
        }
        .padding(Theme.spacing.lg)
        .background(
            RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous)
                .fill(Color(verdict.ink).opacity(Palette.shared.WASH))
        )
        .overlay(
            RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous)
                .strokeBorder(Color(verdict.ink).opacity(Palette.shared.EDGE), lineWidth: 1)
        )
        // why: `contain`, not `combine` — caption and form stay two stops, and the
        // replay stays an action on the form itself.
        .accessibilityElement(children: .contain)
    }

    /// why: a near miss has no autoplay to tell a screen reader what became of the answer,
    /// so the box says its caption and form once as it appears.
    private func announceCorrection(form: String, reason: AlmostReason) {
        announceQueued(ChromeStrings.string(reason.caption, locale: locale) + " " + form)
    }
}

/// Says a line that appeared around the field, queued behind whatever is being spoken, never cutting it off.
@MainActor
func announceQueued(_ line: String) {
    var text = AttributedString(line)
    text.accessibilitySpeechAnnouncementPriority = .low
    AccessibilityNotification.Announcement(text).post()
}

/// The caption over the owed form: a slip of spelling, or the word asked for beside its family's other one.
private extension AlmostReason {
    var caption: String {
        switch self {
        case .typo: return "session.almost.typo"
        case .family: return "session.almost.family"
        }
    }
}

// MARK: - The field's two rules its callers need

extension String {
    /// Nothing but whitespace typed. The state where a typing-first surface's
    /// ONE primary action reveals the answer instead of checking it.
    /// Kern's own answer, not a second one: `.whitespaces` excludes newlines where
    /// kern's trim does not, and a newline-only field offers Reveal like a blank
    /// one rather than a Check that submits nothing.
    var isBlankAnswer: Bool { AnswerNormalizer.companion.isBlankAnswer(raw: self) }
}

/// Asking whichever answer field is on screen for focus. The immediate request
/// covers a field already mounted; the retry covers one mounting in the same
/// frame — a request that arrives before its field exists is simply dropped,
/// and a reveal from a blank field REMOVES it, so the next task mounts a fresh
/// one.
@MainActor
enum AnswerFocus {
    static func claim(_ focused: FocusState<Bool>.Binding, retry: inout Task<Void, Never>?) {
        focused.wrappedValue = true
        retry?.cancel()
        retry = Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(120))
            guard !Task.isCancelled else { return }
            focused.wrappedValue = true
        }
    }
}

// MARK: - Previews

private struct AnswerInputPreviewHost: View {
    @State private var neutral = ""
    @State private var right = "kisu"
    @State private var slip = "kisuu"
    @State private var wrong = "kijiko"
    @State private var empty = ""

    var body: some View {
        VStack(spacing: Theme.spacing.xl) {
            AnswerInputView(text: $neutral, placeholder: "type here")
            AnswerInputView(text: $right, feedback: TurnFeedbackCorrect.shared, placeholder: "type here")
            AnswerInputView(text: $slip,
                            feedback: TurnFeedbackAlmost(correctForm: "kisu", reason: .typo, shownForm: "kisu"),
                            placeholder: "type here",
                            correctionVoice: .init(pronounce: { _ in {} }, isPlaying: { _ in false }))
            AnswerInputView(text: $wrong, feedback: TurnFeedbackRevealed.shared, placeholder: "type here")
            // Inert: revealed, locked and empty — the field renders nothing at
            // all, so this row is deliberately blank.
            AnswerInputView(text: $empty, feedback: TurnFeedbackRevealed.shared, placeholder: "type here")
        }
        .padding(Theme.spacing.xl)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Theme.colors.background)
    }
}

#Preview("All states") {
    AnswerInputPreviewHost()
}

#Preview("All states · dark") {
    AnswerInputPreviewHost()
        .preferredColorScheme(.dark)
}
