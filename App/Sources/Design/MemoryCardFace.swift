import SwiftUI
import SprossKern

/// One card of the memory grid: its back while face down, its word or picture once turned (`FlipCard`).
/// On a shared board a found card wears its finder's ink and name (`MemoryGame.finderInk`).
struct MemoryCardFace: View {
    /// Who found the pair, as the card shows it.
    struct Finder {
        let name: String
        let color: Color
    }

    let face: MemoryFace
    let state: MemoryCardState
    var finder: Finder?

    var body: some View {
        FlipCard(faceUp: state.shown) { front }
            .aspectRatio(3 / 4, contentMode: .fit)
    }

    private var front: some View {
        VStack(spacing: Theme.spacing.xs) {
            if let emoji = face.emoji {
                Text(verbatim: emoji).font(.system(size: face.text == nil ? 40 : 24)) // card-parity: the picture is the face
            }
            if let text = face.text {
                Text(verbatim: text)
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.textPrimary)
                    .multilineTextAlignment(.center)
                    .minimumScaleFactor(0.6)
                    .lineLimit(2)
            }
        }
        .padding(Theme.spacing.xs)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .overlay(alignment: .bottom) { ribbon }
        .background(shape.fill(wash.opacity(state == .found ? Palette.shared.WASH : Palette.shared.FACE_WASH)))
        .overlay { if let finder { shape.strokeBorder(finder.color, lineWidth: 2) } }
        .clipShape(shape)
    }

    @ViewBuilder
    private var ribbon: some View {
        if let finder {
            Text(verbatim: finder.name)
                .font(Theme.typography.badge)
                .foregroundStyle(Theme.colors.onColor)
                .lineLimit(1)
                .truncationMode(.tail)
                .padding(.horizontal, Theme.spacing.xs)
                .frame(maxWidth: .infinity)
                .background(finder.color)
                .accessibilityHidden(true) // why: the card's value already names the finder
        }
    }

    private var wash: Color {
        if let finder { return finder.color }
        return state == .found ? Theme.colors.success : Theme.colors.accent
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
    }
}
