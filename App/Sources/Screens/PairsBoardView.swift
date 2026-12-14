import SwiftUI
import SprossKern

/// A board of pairs standing in the round (`SessionStep.Board`): each word in one column, its meaning in the other,
/// matched by tapping one and then its partner. Which cards stand here, what a tap does and what each card earns are
/// kern's (`PairsPlacement`, `PairsBoards`); this draws the two columns and hands each tap over.
/// Every face is a button VoiceOver reads in its own language, so a board can be cleared without sight.
struct PairsBoardView: View {
    let model: AppModel
    let cardIDs: [String]
    @State private var board: PairsBoard?
    @State private var beat: Task<Void, Never>?

    var body: some View {
        ScrollView {
            VStack(spacing: Theme.spacing.lg) {
                Text("session.pairs.caption").pauseLine()
                if let board {
                    HStack(alignment: .top, spacing: Theme.spacing.md) {
                        column(board.words, board)
                        column(board.meanings, board)
                    }
                    if board.cleared && AutoAdvance.screenReaderOn {
                        Button(action: { reduce(PairsIntent.Done.shared) }) {
                            ActionLabel(key: "common.next", targetLocale: model.targetChromeLocale)
                        }
                        .buttonStyle(.borderedProminent)
                        .controlSize(.large)
                    }
                }
            }
            .padding(.vertical, Theme.spacing.lg)
        }
        .onAppear {
            guard board == nil, let box = model.box else { return }
            board = PairsBoards.shared.deal(box: box, cardIds: cardIDs, seed: Date().epochMillis, nowEpochMillis: Date().epochMillis)
        }
        .onDisappear { beat?.cancel() }
    }

    private func column(_ faces: [PairsFace], _ board: PairsBoard) -> some View {
        VStack(spacing: Theme.spacing.sm) {
            ForEach(faces, id: \.self) { face in
                faceButton(face, state: board.state(face: face))
            }
        }
        .frame(maxWidth: .infinity)
    }

    private func faceButton(_ face: PairsFace, state: PairsFaceState) -> some View {
        Button { reduce(PairsIntent.Tap(face: face)) } label: {
            Text(verbatim: face.text)
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textPrimary)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity, minHeight: Theme.reserve.tile)
                .padding(Theme.spacing.sm)
                .background(
                    RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                        .fill(fill(state))
                )
                .overlay(
                    RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                        .strokeBorder(Theme.colors.accent, lineWidth: state == .selected ? 2 : 0)
                )
                .overlay(alignment: .topTrailing) { mark(state) }
        }
        .buttonStyle(ChipButtonStyle())
        .disabled(state == .matched)
        .spoken(face.text, language: face.lang)
        .accessibilityAddTraits(state == .selected ? .isSelected : [])
        .accessibilityValue(spoken(state.verdict))
        .animation(.cardReveal, value: state)
    }

    private func fill(_ state: PairsFaceState) -> Color {
        switch state {
        case .matched: Theme.colors.success.opacity(Palette.shared.WASH)
        case .missed: Theme.colors.wrong.opacity(Palette.shared.WASH)
        default: Theme.colors.surfaceTint
        }
    }

    @ViewBuilder
    private func mark(_ state: PairsFaceState) -> some View {
        if let mark = state.mark {
            MarkImage(mark).font(.title3).padding(Theme.spacing.sm).accessibilityHidden(true)
        }
    }

    private func spoken(_ verdict: ChoiceVerdict?) -> Text {
        if verdict == .correct { return Text("a11y.verdict.correct") }
        if verdict == .wrong { return Text("a11y.verdict.wrong") }
        return Text(verbatim: "")
    }

    private func reduce(_ intent: PairsIntent) {
        guard let current = board else { return }
        let reduction = PairsBoards.shared.reduce(board: current, intent: intent, nowEpochMillis: Date().epochMillis)
        board = reduction.board
        for effect in reduction.effects {
            switch onEnum(of: effect) {
            case .answer(let done):
                beat?.cancel()
                withAnimation(.cardFlip) { model.answerBoard(done.ratings) }
            case .cued(let cued):
                carryOut(cued.cue)
            }
        }
    }

    private func carryOut(_ cue: Cue) {
        switch onEnum(of: cue) {
        case .armAdvance(let arm):
            AutoAdvance.schedule(arm.beat, &beat) { reduce(PairsIntent.Done.shared) }
        case .cancelAdvance:
            beat?.cancel()
        case .tone(let tone):
            Sound.play(tone.kind)
        case .releaseFocus:
            break
        }
    }
}
