import SwiftUI
import SprossKern

/// A card that turns about its vertical axis between its back and its face:
/// the memory game's cards, and the choice tiles while they wait out the recall pause.
/// The face sets the card's size; with Reduce Motion the face simply changes.
struct FlipCard<Front: View>: View {
    let faceUp: Bool
    @ViewBuilder let front: Front
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        // why: a face-up card rests unturned and the back is the side turned round,
        // so a card that is never turned is drawn plainly.
        front
            .opacity(faceUp ? 1 : 0)
            .background {
                CardBack()
                    .rotation3DEffect(.degrees(reduceMotion ? 0 : 180), axis: (x: 0, y: 1, z: 0))
                    .opacity(faceUp ? 0 : 1)
            }
            .rotation3DEffect(.degrees(reduceMotion || faceUp ? 0 : -180), axis: (x: 0, y: 1, z: 0))
            .animation(reduceMotion ? nil : .cardTurn, value: faceUp)
    }
}

/// A face-down card: the accent's wash over the card surface, with a leaf.
struct CardBack: View {
    var body: some View {
        RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
            .fill(Theme.colors.accent.opacity(Palette.shared.WASH))
            .background(Theme.colors.surface, in: RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous))
            .overlay(Image(systemName: "leaf").font(.title2).foregroundStyle(Theme.colors.accent))
    }
}

extension Animation {
    /// A card turning over.
    static let cardTurn = Animation.easeInOut(duration: 0.3)
}
