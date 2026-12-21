import SwiftUI
import SprossKern

/// The 2×2 a multiple-choice question is answered off, wherever one is asked:
/// a review card's choice turn, the letters ladder's opening stages and the calendar's warm-up Sprosse.
///
/// What is shared is the VERDICT skin — the tints an answered tile takes, the
/// mark that carries correctness for anyone who cannot tell those tints apart,
/// the tile going dead once a pick has landed, and what VoiceOver hears. That
/// half must never drift between two drills; a learner reading a wrong pick as
/// right on one screen and not the other is one app behaving as two.
///
/// What is NOT shared is how an option is SET, which is the only real
/// difference: a letterform is a picture and is set at picture size, a calendar
/// name is prose. `label` covers the other one — a bare Cyrillic glyph read by
/// a German engine is a guess where "Buchstabe ч" is not, while a name needs no
/// help being read as itself.
struct DrillChoiceGrid: View {
    /// The options in kern's own shuffled order — both platforms render the
    /// same draw, so a seeded run is reproducible.
    let options: [String]
    /// Which of them is right; the grid marks it once a pick has landed.
    let answer: String
    /// What was picked, or nil while the question is still owed.
    let chosen: String?
    /// The mark a right pick wears for its pace (kern `ChoiceGrading.pace`), nil where the pick is not timed.
    var pace: String? = nil
    /// How one option is set on its tile, from the question's sizes where it is read as a picture.
    let font: (Theme.Prompt) -> Font
    /// What a screen reader hears in place of the bare text, where the bare
    /// text is not a word. nil ⇒ the text reads as itself.
    var label: ((String) -> Text)?
    /// The prompt still stands alone for its recall pause: the tiles keep their place face down,
    /// turn over when it ends, and a tap on one asks for the options early (`AnswerControls.Slot.Choices.held`).
    var held = false
    var showOptions: () -> Void = {}
    /// Options that are words and phrases wrap over lines rather than shrink.
    var wraps = false
    let pick: (String) -> Void
    @Environment(\.prompt) private var prompt

    var body: some View {
        LazyVGrid(columns: [GridItem(.flexible(), spacing: Theme.spacing.md),
                            GridItem(.flexible(), spacing: Theme.spacing.md)],
                  spacing: Theme.spacing.md) {
            ForEach(options, id: \.self) { option in
                tile(option)
            }
        }
        .animation(.cardReveal, value: chosen)
    }

    private func tile(_ option: String) -> some View {
        // The tile's state and what it announces are kern's (`ChoiceTile`).
        let state = ChoiceTile.companion.of(option: option, answer: answer, chosen: chosen)
        return Button {
            if held { showOptions() } else { pick(option) }
        } label: {
            // why: the face keeps its size through the pause, so nothing reflows when the options come up.
            FlipCard(faceUp: !held) {
                Text(verbatim: option)
                    .font(font(prompt))
                    .foregroundStyle(Theme.colors.textPrimary)
                    .multilineTextAlignment(.center)
                    .lineLimit(wraps ? nil : 1)
                    .minimumScaleFactor(wraps ? 1 : 0.4)
                    .frame(maxWidth: .infinity, minHeight: Theme.reserve.tile)
                    .padding(Theme.spacing.md)
                    .background(
                        RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                            .fill(fill(state))
                    )
                    .overlay(alignment: .topTrailing) { mark(state) }
                    .overlay(alignment: .topLeading) { paceMark(option) }
            }
        }
        .buttonStyle(ChipButtonStyle())
        .verdictMotion(state.motion)
        .disabled(state != .open)
        .accessibilityLabel(label?(option) ?? Text(verbatim: option))
        .accessibilityValue(spoken(state.verdict))
        // why: VoiceOver never meets the pause (the options come up at once), so a held tile is no stop of its own.
        .accessibilityHidden(held)
    }

    private func fill(_ state: ChoiceTile) -> Color {
        if state == .answer { return Theme.colors.success.opacity(Palette.shared.WASH) }
        if state == .wrongPick { return Theme.colors.wrong.opacity(Palette.shared.WASH) }
        return Theme.colors.surfaceTint
    }

    private func spoken(_ verdict: ChoiceVerdict?) -> Text {
        if verdict == .correct { return Text("a11y.verdict.correct") }
        if verdict == .wrong { return Text("a11y.verdict.wrong") }
        return Text(verbatim: "")
    }

    @ViewBuilder
    private func mark(_ state: ChoiceTile) -> some View {
        if let mark = state.mark {
            markImage(mark)
        }
    }

    @ViewBuilder
    private func paceMark(_ option: String) -> some View {
        if option == chosen, let pace {
            Text(verbatim: pace)
                .font(.footnote)
                .padding(Theme.spacing.sm)
                .accessibilityHidden(true)
        }
    }

    private func markImage(_ mark: Mark) -> some View {
        MarkImage(mark)
            .font(.title3)
            .padding(Theme.spacing.sm)
            .accessibilityHidden(true)
    }
}
