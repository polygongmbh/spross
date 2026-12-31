import SwiftUI
import SprossKern

/// The one tile an answer is tapped on, whichever surface asks: a choice, a face of a pairs board, a memory card.
/// It draws kern's `TileLook` around `content`, which brings its own size and padding.
struct AnswerTile<Content: View>: View {
    let look: TileLook
    /// Whose found pair this is on a shared memory board: their ink in place of the verdict's green.
    var ink: Color?
    /// Whether the verdict's mark shows; a tile that says the verdict another way leaves it out.
    var marked = true
    @ViewBuilder let content: Content

    var body: some View {
        content
            .foregroundStyle(Theme.colors.textPrimary)
            // why: the wash is translucent, so it lies on the card surface, clear of a black page.
            .background(shape.fill(fill).background(shape.fill(Theme.colors.surface)))
            .overlay(shape.strokeBorder(outline, lineWidth: 2))
            .overlay(alignment: .topTrailing) {
                if marked, let mark = look.mark {
                    MarkImage(mark).font(.title3).padding(Theme.spacing.sm).accessibilityHidden(true)
                }
            }
            .clipShape(shape)
    }

    private var fill: Color {
        switch look {
        case .right, .wrong: verdictInk.opacity(Palette.shared.TILE_WASH)
        case .resting, .selected: Theme.colors.surfaceTint
        }
    }

    private var outline: Color {
        switch look {
        case .right, .wrong: verdictInk.opacity(Palette.shared.EDGE)
        case .selected: Theme.colors.accent
        case .resting: .clear
        }
    }

    private var verdictInk: Color { look == .wrong ? Theme.colors.wrong : ink ?? Theme.colors.success }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
    }
}

extension TileLook {
    /// The verdict in words, for the tile's accessibility value; empty where there is none.
    var spoken: Text {
        switch verdict {
        case .correct: Text("a11y.verdict.correct")
        case .wrong: Text("a11y.verdict.wrong")
        case nil: Text(verbatim: "")
        }
    }
}
