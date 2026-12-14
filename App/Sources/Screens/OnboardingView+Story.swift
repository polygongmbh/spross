import SwiftUI
import SprossKern

/// The picker's one story page: where things are, how a round is answered,
/// and that the difficulty follows the learner.
///
/// It stands BETWEEN the pick and the box being built, which is the only place it can:
/// activating the profile ends onboarding (`phase → .ready`) and takes the sheet with it,
/// so a page shown afterwards would have nothing to stand on. Reading it also covers the
/// join, so the wait for a first box is spent on something.
///
/// The tour names each stop by the name its own screen carries, so the learner
/// recognizes it on arrival, and each line says what to do there. No word about
/// scheduling: the session coaches the round's own moments as they apply (`SessionCoach`),
/// which is why this stays short.
extension OnboardingView {

    // MARK: - Where things are and what a round asks

    var tourPage: some View {
        OnboardingStoryPage(emoji: page.emoji,
                            title: "onboarding.tour.title",
                            actionLabel: "onboarding.start",
                            busy: starting,
                            action: { start() }) {
            VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                ForEach(OnboardingTourStop.allCases, id: \.self) { stop in
                    let (title, body) = Self.tourCopy(stop)
                    tourStop(stop.emoji, title, body)
                }
            }
            VStack(alignment: .leading, spacing: Theme.spacing.sm) {
                Text("onboarding.tour.round.title")
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.textPrimary)
                paragraph("onboarding.tour.round")
                Text("onboarding.tour.adaptive")
                    .font(Theme.typography.body)
                    .foregroundStyle(Theme.colors.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    /// Each stop's name is the key its own screen shows, so the two can never disagree.
    private static func tourCopy(_ stop: OnboardingTourStop) -> (LocalizedStringKey, LocalizedStringKey) {
        switch stop {
        case .home: ("home.name", "onboarding.tour.home")
        case .box: ("box.name", "onboarding.tour.box")
        case .meadow: ("trainer.hub.title", "onboarding.tour.meadow")
        }
    }

    /// One stop: its glyph, its name, and what the learner does there.
    private func tourStop(_ emoji: String,
                          _ title: LocalizedStringKey,
                          _ body: LocalizedStringKey) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: Theme.spacing.md) {
            // why: verbatim — a plain Text would take the emoji for a localization key.
            Text(verbatim: emoji)
                .font(Theme.typography.headline)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: Theme.spacing.xs) {
                Text(title)
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.textPrimary)
                Text(body)
                    .font(Theme.typography.body)
                    .foregroundStyle(Theme.colors.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        // why: name and meaning are one thought — VoiceOver stops on the stop, not twice inside it.
        .accessibilityElement(children: .combine)
    }

    /// The page's prose, in the learner's own voice — full strength, since it is
    /// the page's substance and not a footnote to the heading above it.
    private func paragraph(_ key: LocalizedStringKey) -> some View {
        Text(key)
            .font(Theme.typography.body)
            .foregroundStyle(Theme.colors.textPrimary)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
}

// MARK: - OnboardingHero

/// The face of an onboarding page: a mark large enough to be seen across the room,
/// and the page's title under it.
struct OnboardingHero<Trailing: View>: View {
    let emoji: String
    let title: LocalizedStringKey
    /// Stands beside the emoji in the space to its right, wrapping inside it,
    /// so a long label never covers the centered emoji.
    @ViewBuilder var trailing: Trailing

    var body: some View {
        VStack(spacing: Theme.spacing.lg) {
            HStack(spacing: 0) {
                Color.clear.frame(maxWidth: .infinity, maxHeight: 0)
                // why: verbatim — a plain Text would take the emoji for a localization key
                // and read the key back on a screen that has no entry for it.
                Text(verbatim: emoji)
                    .font(.system(size: 56)) // card-parity: the story page's own glyph, not a card prompt
                    .accessibilityHidden(true)
                trailing.frame(maxWidth: .infinity, alignment: .trailing)
            }
            Text(title)
                .font(Theme.typography.title)
                .foregroundStyle(Theme.colors.textPrimary)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
        }
        .frame(maxWidth: .infinity)
    }
}

extension OnboardingHero where Trailing == EmptyView {
    init(emoji: String, title: LocalizedStringKey) {
        self.init(emoji: emoji, title: title) { EmptyView() }
    }
}

// MARK: - OnboardingStoryPage

/// A page that tells rather than asks: centered hero, a slot of left-aligned prose,
/// and the way on. The picker keeps its own rhythm, a form being a different shape of page.
///
/// The page stands alone on `Theme.colors.background`: no card, no panel, nothing for the eye
/// to weigh before it reads.
struct OnboardingStoryPage<Content: View>: View {
    let emoji: String
    let title: LocalizedStringKey
    let actionLabel: LocalizedStringKey
    /// The commit is running: the primary spins, and nothing on the page can be tapped.
    var busy: Bool = false
    var action: () -> Void
    @ViewBuilder var content: Content

    var body: some View {
        VStack(spacing: Theme.spacing.xl) {
            OnboardingHero(emoji: emoji, title: title)
            content
            Button(action: action) {
                Group {
                    if busy {
                        ProgressView().tint(Theme.colors.onAccent)
                    } else {
                        Text(actionLabel)
                    }
                }
                .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .disabled(busy)
        }
    }
}
