import SwiftUI
import SprossKern

// MARK: - Shared modifiers & the chip button style

extension View {
    /// The one card FACE: the surface fill on the page, flat as iOS draws grouped content.
    /// Every card a session puts up — vocabulary, drill prompt, listening prompt — wears this.
    func cardSurface() -> some View {
        background(
            RoundedRectangle(cornerRadius: Theme.radius.card, style: .continuous)
                .fill(Theme.colors.surface)
        )
    }

    /// A secondary action: the system's tinted button in primary ink, so its label holds full contrast
    /// without borrowing the primary clay fill.
    func secondaryAction() -> some View {
        buttonStyle(.bordered).tint(Theme.colors.textPrimary)
    }

    /// A field's or input row's surface: the control corner, filled, with a hairline edge.
    func controlSurface() -> some View {
        background(
            RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous)
                .fill(Theme.colors.surface)
        )
        .overlay(
            RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous)
                .strokeBorder(Theme.colors.separator, lineWidth: 1)
        )
    }

    /// The one tinted capsule a standing wears: a word — never a color alone —
    /// over that color's own wash (kern's `Palette.WASH`),
    /// so a badge reads the same on a card as on a recessed row.
    /// The wash is what makes it a standing rather than a control:
    /// a saturated fill is what a button wears, and a row of solid slabs beside
    /// each other is unreadable.
    func pill(_ color: Color) -> some View {
        font(Theme.typography.caption)
            .foregroundStyle(color)
            .padding(.horizontal, Theme.spacing.md)
            .padding(.vertical, Theme.spacing.xs + 1)
            .background(color.opacity(Palette.shared.WASH), in: Capsule())
    }

    /// The one inline PANEL: a block of the page — a table's rows, a ladder, a
    /// list of notes — set on the surface color at the card radius, full width,
    /// with its own inset and container shape so nested rows draw concentrically.
    func panelSurface(_ fill: Color = Theme.colors.surface,
                      vertical: CGFloat = Theme.spacing.lg) -> some View {
        padding(.horizontal, Theme.spacing.lg)
            .padding(.vertical, vertical)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: Theme.radius.card, style: .continuous)
                    .fill(fill)
            )
            .containerShape(.rect(cornerRadius: Theme.radius.card, style: .continuous))
    }
}

/// Pressed-state feedback for every chip-shaped control:
/// the hub's chips, a drill's choice tiles, a scramble's tile bank and the listening row.
/// It leaves a disabled chip undimmed: the chip's face draws its own state (a graded tile, a spent word),
/// and a lock after grading must not fade the verdict.
struct ChipButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .opacity(configuration.isPressed ? 0.7 : 1)
    }
}
