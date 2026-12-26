import SwiftUI
import SprossKern

/// One card of the memory grid: its back while face down, its word or picture on the shared `AnswerTile` once turned (`FlipCard`).
/// On a shared board a found card wears its finder's ink and name (`MemoryGame.finderInk`).
struct MemoryCardFace: View {
    /// Who found the pair, as the card shows it.
    struct Finder {
        let name: String
        let color: Color
        let label: Color
    }

    let face: MemoryFace
    let look: TileLook
    /// Whether the face shows: turned, or on an open board, always (`MemoryGame.faceUp`).
    let faceUp: Bool
    var finder: Finder?
    /// The back's color: the current player's on a shared board (`MemoryGame.turnInk`).
    var back = Theme.colors.accent
    /// Bumped as the card's pair is found: the card springs up once its face is turned.
    var pop = 0
    /// Bumped as the card is half of a miss: the card shakes once its face is turned.
    var shake = 0

    var body: some View {
        FlipCard(faceUp: faceUp, back: back) { front }
            .keyframeAnimator(initialValue: 1.0, trigger: pop) { content, scale in
                content.scaleEffect(scale)
            } keyframes: { _ in
                LinearKeyframe(1.0, duration: Self.turned)
                SpringKeyframe(1.14, duration: 0.15)
                SpringKeyframe(1.0, duration: 0.35)
            }
            .keyframeAnimator(initialValue: 0.0, trigger: shake) { content, offset in
                content.offset(x: offset)
            } keyframes: { _ in
                LinearKeyframe(0.0, duration: Self.turned)
                CubicKeyframe(-6, duration: 0.06)
                CubicKeyframe(6, duration: 0.08)
                CubicKeyframe(-4, duration: 0.08)
                CubicKeyframe(0, duration: 0.06)
            }
    }

    /// How long the flip takes before a pop or shake starts, so it lands on the face (`Animation.cardTurn`).
    private static let turned: TimeInterval = 0.3

    private var front: some View {
        AnswerTile(look: look, ink: finder?.color) {
            VStack(spacing: Theme.spacing.xs) {
                if let emoji = face.emoji {
                    Text(verbatim: emoji).font(.system(size: face.text == nil ? 40 : 24)) // card-parity: the picture is the face
                }
                if let text = face.text {
                    Text(verbatim: text)
                        .font(Theme.typography.headline)
                        .multilineTextAlignment(.center)
                        .minimumScaleFactor(0.6)
                        .lineLimit(2)
                }
            }
            .padding(Theme.spacing.xs)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .overlay(alignment: .bottom) { ribbon }
        }
    }

    @ViewBuilder
    private var ribbon: some View {
        if let finder {
            Text(verbatim: finder.name)
                .font(Theme.typography.badge)
                .foregroundStyle(finder.label)
                .lineLimit(1)
                .truncationMode(.tail)
                .padding(.horizontal, Theme.spacing.xs)
                .frame(maxWidth: .infinity)
                .background(finder.color)
                .accessibilityHidden(true) // why: the card's value already names the finder
        }
    }
}
