import SprossKern
import SwiftUI

// MARK: - SummaryScaffold
//
// The screen a round stops on — the session summary and a drill's pause
// alike: a hero, one title, the round's tally, a milestone line where
// something new was reached, an optional hint, and the exit pair on the
// bottom edge. Each fills the slots with words; the layout, the type, the
// ways out and the celebration are this one's, so the two never drift apart
// (`docs/design.md` § Counts & sessions).

struct SummaryScaffold<Hero: View>: View {
    let title: Text
    var tally: Text?
    /// What the round reached that no earlier one had, set off in the accent.
    var milestone: Text?
    /// Why stopping is the better call, where the round says so.
    var hint: Text?
    /// Names what the hero shows, right under it.
    var heroLabel: Text?
    let onDone: () -> Void
    /// Left out where there is no box to brief (`AppModel.hasBriefing`).
    var onTalk: (() -> Void)?
    /// Left out when there is nothing more to practice.
    var onPractice: (() -> Void)?
    /// Confetti and the cheer as the screen arrives, both replayed by a tap anywhere but the buttons.
    var celebrated = true
    /// Handed the height a hero may grow to — a grown tree's ceiling — and the
    /// replay count, which a hero with its own burst replays on.
    @ViewBuilder let hero: (_ ceiling: CGFloat, _ celebration: Int) -> Hero

    /// Bumped on every replay; ConfettiView adds a wave per value.
    @State private var celebration = 0

    var body: some View {
        VerticalBarReader { inBar in
            if inBar {
                // Where the window has the system's bar, it holds the ✕ on top and Done under it;
                // the ways on keep their words in the content.
                NavigationStack {
                    page(done: false)
                        .presentationActions(close: BarAction("common.close", .close, action: onDone),
                                             confirm: BarAction("common.done", .done, action: onDone))
                }
                .tint(Theme.colors.accent)
            } else {
                page(done: true)
                    .sessionCloseCorner(label: "common.done", action: onDone)
            }
        }
    }

    private func page(done: Bool) -> some View {
        // why: Spacer()-centered content overflows a fixed frame under large
        // Dynamic Type — a fixed hero height leaves no give, so the caption
        // below it got compressed and truncated instead. A GeometryReader'd
        // min-height keeps the centering when everything fits and falls back
        // to scrolling when it does not.
        GeometryReader { geo in
            ScrollView {
                content(ceiling: geo.size.height * AreaTree.shared.HERO_SHARE)
                    .barAwarePadding(Theme.spacing.xl)
                    .frame(minWidth: geo.size.width, minHeight: geo.size.height)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        // why: inside any toolbar host — a tap gesture around it swallows the bar's buttons.
        .modifier(Celebration(active: celebrated, run: $celebration))
        // why: the actions stay on the bottom edge however far the results scroll.
        .safeAreaInset(edge: .bottom) {
            SessionExitButtons(onDone: done ? onDone : nil, onTalk: onTalk, onPractice: onPractice)
                .barAwarePadding(.horizontal, Theme.spacing.xl)
        }
        .measuredReadableColumn()
        .background(Theme.colors.background.ignoresSafeArea())
    }

    private func content(ceiling: CGFloat) -> some View {
        VStack(spacing: Theme.spacing.xl) {
            Spacer()
            VStack(spacing: Theme.spacing.sm) {
                hero(ceiling, celebration)
                heroLabel?
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.textSecondary)
            }
            title
                .font(Theme.typography.hero)
                .foregroundStyle(Theme.colors.textPrimary)
                .minimumScaleFactor(0.8)
            VStack(spacing: Theme.spacing.sm) {
                tally?
                    .font(Theme.typography.lead)
                    .foregroundStyle(Theme.colors.textSecondary)
                milestone?
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.accent)
            }
            .accessibilityElement(children: .combine)
            hint?
                .font(Theme.typography.subheadline)
                .foregroundStyle(Theme.colors.textSecondary)
            Spacer()
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
    }
}

/// Confetti and the cheer as the screen arrives, both replayed by a tap anywhere but the buttons.
private struct Celebration: ViewModifier {
    let active: Bool
    @Binding var run: Int

    func body(content: Content) -> some View {
        if active {
            content
                .overlay(ConfettiView(run: run).ignoresSafeArea())
                .contentShape(Rectangle())
                .onTapGesture {
                    run += 1
                    Sound.cheer()
                }
                .onAppear { Sound.cheer() }
        } else {
            content
        }
    }
}

/// The emoji a summary stands under where no tree takes the hero slot,
/// springing in as the screen arrives and again on every replay.
struct SummaryGlyph: View {
    let glyph: String
    /// The scaffold's replay count.
    var celebration = 0

    @State private var popped = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Text(verbatim: glyph)
            .font(.system(size: 88)) // card-parity: the summary's own glyph, not a card prompt
            .scaleEffect(popped || reduceMotion ? 1 : 0.4)
            .rotationEffect(.degrees(popped || reduceMotion ? 0 : -25))
            .animation(reduceMotion ? nil : .bouncy, value: popped)
            .accessibilityHidden(true) // why: purely celebratory; the title carries the message
            .onAppear { popped = true }
            .onChange(of: celebration) { replay() }
    }

    /// Snaps back to rest with no animation, then pops again on the next runloop turn so the spring actually replays.
    private func replay() {
        var reset = Transaction()
        reset.disablesAnimations = true
        withTransaction(reset) { popped = false }
        DispatchQueue.main.async { popped = true }
    }
}

// MARK: - SessionExitButtons
//
// The pair every finished round exits through — the session summary and a
// drill's pause alike, so the two screens never disagree about which way out
// is the default one.

struct SessionExitButtons: View {
    /// Left out where the system's bar holds Done.
    var onDone: (() -> Void)?
    /// Left out where there is no box to brief (`AppModel.hasBriefing`).
    var onTalk: (() -> Void)?
    /// Left out when there is nothing more to practice.
    var onPractice: (() -> Void)?

    var body: some View {
        VStack(spacing: Theme.spacing.md) {
            // why: the round that was planned is done — stopping takes the
            // full-width primary on the bottom edge, and the two ways of going
            // on share one row above it rather than stacking as more slabs.
            HStack(spacing: Theme.spacing.md) {
                // why: the words are warm — the one moment a conversation about
                // them costs nothing to offer; it asks rather than instructs.
                if let onTalk { secondary("session.done.talk", icon: "bubble.left.and.bubble.right", onTalk) }
                if let onPractice { secondary("session.done.keepPracticing", icon: "arrow.right", onPractice) }
            }
            // why: a label that wraps grows its own button only — the pair keeps one height.
            .fixedSize(horizontal: false, vertical: true)
            if let onDone {
                Button(action: onDone) {
                    Label("common.done", systemImage: "checkmark").frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
            }
        }
        // why: a celebration ending flush against the bottom edge reads as a
        // form to dismiss; the pair sits off it instead.
        .padding(.bottom, Theme.spacing.xl)
    }

    private func secondary(_ title: LocalizedStringKey, icon: String,
                           _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            // why: a Label pins its icon to the first line — a wrapped title left it riding high.
            HStack(spacing: Theme.spacing.sm) {
                Image(systemName: icon)
                Text(title)
                    .lineLimit(2)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(.bordered)
    }
}
