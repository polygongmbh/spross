import SprossKern
import SwiftUI

// MARK: - SessionScaffold
//
// Session container chrome: close button + session progress bar on top,
// arbitrary content below — or, where the system shows its vertical bar, the same chrome as items in the
// system's toolbar (`SystemBar`), the content taking the full width. Pure chrome — knows nothing about cards.

struct SessionScaffold<Content: View>: View {
    /// 1-based position of the current card in the composed session.
    let position: Int
    let total: Int
    /// Answered items in order; when non-empty the bar renders one colored
    /// segment per answer (green right / amber tough / brick wrong) with
    /// the unanswered remainder neutral.
    var outcomes: [AnswerOutcome] = []
    /// Opt-in: only runs that read words aloud show the switch for it.
    var showsMuteButton: Bool = false
    /// A run whose sound no mute reaches (the letter drill): the low-volume
    /// hint stands whatever the switch says.
    var speaksPastMute: Bool = false
    /// The run's own line under the bar — a drill's score line — kept still
    /// while the content under it scrolls; nil where the bar says it all.
    var status: AnyView?
    var onClose: () -> Void = {}
    @ViewBuilder var content: Content

    @State private var keyboardUp = false

    private var fraction: Double {
        guard total > 0 else { return 0 }
        return Double(position - 1) / Double(total)
    }

    var body: some View {
        // why: read outside the stack, whose own toolbar this switches, so the answer cannot flip it back.
        VerticalBarReader { inBar in NavigationStack {
            PanesReader { _ in
                VStack(spacing: 0) {
                    if !inBar { topBar }
                    volumeHint
                    status?.padding(.top, Theme.spacing.md)
                    content
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .padding(.top, Theme.spacing.lg)
                }
                .typeScaled(session: true)
                .barAwarePadding(Theme.spacing.lg)
                .sessionSystemBar(enabled: inBar, showsProgress: !keyboardUp, readsAloud: showsMuteButton, onClose: onClose) {
                    VerticalBarReader { vertical in
                        progressBar(vertical: vertical)
                            .frame(width: vertical ? 10 : 160, height: vertical ? 240 : 10)
                    }
                } readAloud: {
                    readAloudSwitch(inBar: true)
                }
            }
            .background(Theme.colors.background.ignoresSafeArea())
        }
        .holdsRunAudio(holdsAudio)
        // why: the upright bar is only as tall as the keyboard leaves it, too short for the progress beside its buttons.
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in keyboardUp = true }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in keyboardUp = false }
        }
    }

    /// Whether this run makes a sound by itself right now.
    private var holdsAudio: Bool {
        speaksPastMute || (showsMuteButton && !Pronouncer.shared.muted)
    }

    private var volumeHint: some View {
        VolumeHint(active: holdsAudio)
    }

    private var topBar: some View {
        HStack(spacing: Theme.spacing.md) {
            SessionCloseButton(action: onClose)
            progressBar(vertical: false)
                .frame(height: 10)
            if showsMuteButton { readAloudButton }
        }
        .clearsWindowControls()
    }

    /// Fills along its length — across on a phone, downward in an upright system bar.
    private func progressBar(vertical: Bool) -> some View {
        GeometryReader { geo in
            let length = vertical ? geo.size.height : geo.size.width
            if outcomes.isEmpty {
                ZStack(alignment: vertical ? .top : .leading) {
                    Capsule().fill(Theme.colors.separator)
                    Capsule()
                        .fill(Theme.colors.accent)
                        .frame(width: vertical ? nil : max(length * fraction, 10),
                               height: vertical ? max(length * fraction, 10) : nil)
                }
            } else {
                // The window and the partings are kern's (`SegmentsBar`).
                let bar = SegmentsBar(answered: Int32(outcomes.count),
                                      remaining: Int32(max(total - outcomes.count, 0)))
                let visible = outcomes.suffix(Int(bar.shown))
                let remaining = Int(bar.remaining)
                let slots = Int(bar.slots)
                let spacing = CGFloat(bar.gap)
                // The partings come off the row before any slot is measured,
                // so the remainder takes its share of what is LEFT for
                // segments — from the full width it charged every gap to the
                // answered side, drawing the fill short of the bar.
                let forSegments = max(length - CGFloat(visible.count) * spacing, 0)
                let rest = forSegments * CGFloat(remaining) / CGFloat(slots)
                let stack = vertical ? AnyLayout(VStackLayout(spacing: spacing))
                    : AnyLayout(HStackLayout(spacing: spacing))
                stack {
                    ForEach(Array(visible.enumerated()), id: \.offset) { _, outcome in
                        Rectangle().fill(Color(outcome.ink))
                    }
                    if remaining > 0 {
                        Rectangle()
                            .fill(Theme.colors.separator)
                            .frame(width: vertical ? nil : rest, height: vertical ? rest : nil)
                    }
                }
                .clipShape(Capsule())
            }
        }
        .animation(.easeOut(duration: 0.3), value: outcomes.count)
        .animation(.easeOut(duration: 0.3), value: fraction)
        .accessibilityHidden(true)
    }

    /// Constant chrome, so it costs the card below it not one point of layout —
    /// which is why the switch lives up here and not on the card itself.
    ///
    /// It governs the SPOKEN WORDS only. The feedback chimes are Sound's and
    /// deliberately stay outside its scope; a global sound switch, if it is ever wanted, is its own thing.
    /// A tap holds for this launch, the audio setting is the stored choice.
    private var readAloudButton: some View {
        readAloudSwitch(inBar: false).buttonStyle(.plain)
    }

    /// In the system's bar the button takes the bar's own look rather than its circle.
    private func readAloudSwitch(inBar: Bool) -> some View {
        Button {
            Pronouncer.shared.switchReadAloud()
        } label: {
            let icon = Image(systemName: readAloudSymbol)
            if inBar {
                icon
            } else {
                icon.chromeDisc()
            }
        }
        // why: ONE label, the state as the VALUE — a label that flips with the
        // state leaves VoiceOver announcing the action as if it were the
        // condition ("Ton an" on a muted app).
        .accessibilityLabel("a11y.action.readAloud")
        .accessibilityValue(readAloudValue)
    }

    /// The plain speaker pair, not the .bubble one: SF Symbols has no slashed twin for it.
    private var readAloudSymbol: String {
        switch Pronouncer.shared.readAloud {
        case .on: "speaker.wave.2"
        case .off: "speaker.slash"
        }
    }

    private var readAloudValue: LocalizedStringKey {
        switch Pronouncer.shared.readAloud {
        case .on: "a11y.state.on"
        case .off: "a11y.state.off"
        }
    }
}

// MARK: - Endless chrome

extension SessionScaffold {
    /// The chrome for a run that may or may not still be counting toward a
    /// composed plan. Endless — every drill, and a review run once "Weiter
    /// üben" has switched it — shows exactly the one card in front of the
    /// learner as the bar's open segment: kern may pull a whole batch on an
    /// endless refill, but the learner never sees that batch as a plan with
    /// an end (`DrillRunning.runScreen`, `SessionView`).
    static func running(endless: Bool,
                        position: Int = 1,
                        total: Int = 1,
                        outcomes: [AnswerOutcome],
                        showsMuteButton: Bool = false,
                        speaksPastMute: Bool = false,
                        status: AnyView? = nil,
                        onClose: @escaping () -> Void,
                        @ViewBuilder content: () -> Content) -> SessionScaffold {
        SessionScaffold(position: endless ? outcomes.count + 1 : position,
                        total: endless ? outcomes.count + 1 : total,
                        outcomes: outcomes,
                        showsMuteButton: showsMuteButton,
                        speaksPastMute: speaksPastMute,
                        status: status,
                        onClose: onClose,
                        content: content)
    }
}

// MARK: - SessionCloseButton

/// The way out of a running session — and, in the same corner, out of the
/// screen that ends it. The thumb that closed one round early finds the next
/// round's exit where it left it, without a trip to the bottom of the screen.
struct SessionCloseButton: View {
    var label: LocalizedStringKey = "a11y.action.endSession"
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "xmark").chromeDisc()
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

private extension Image {
    /// The tinted circle a run's top bar buttons are drawn in.
    /// Their button style is plain: the automatic one adds a capsule of its own under the system's Button Shapes setting.
    func chromeDisc() -> some View {
        font(.subheadline.weight(.bold))
            .foregroundStyle(Theme.colors.textSecondary)
            .frame(width: 44, height: 44)
            .background(Circle().fill(Theme.colors.surfaceTint))
            .contentShape(Circle())
    }
}

extension View {
    /// Hangs the close button in the top-left corner of a summary screen, at
    /// the inset `SessionScaffold` uses — so it lands under the same thumb.
    func sessionCloseCorner(label: LocalizedStringKey = "a11y.action.endSession",
                            action: @escaping () -> Void) -> some View {
        overlay(alignment: .topLeading) {
            SessionCloseButton(label: label, action: action)
                .clearsWindowControls()
                .padding(Theme.spacing.lg)
        }
    }
}

// MARK: - Previews

#Preview("Session chrome") {
    SessionScaffold(position: 4, total: 12, onClose: {}) {
        VStack(spacing: Theme.spacing.xl) {
            QuestionCardView(question: Question(
                key: "kijiko", ask: nil,
                prompt: .init(text: "kijiko", lang: "sw", form: .word, article: nil, gender: nil,
                              marker: nil, fixedLeading: 0, saying: nil),
                answer: .init(text: "Löffel", lang: "de", form: .word, article: "der", gender: .masculine,
                              marker: nil, fixedLeading: 0, saying: nil),
                emoji: "🥄", emojiCue: .upfront, emojiIsQuestion: false, hint: nil,
                opens: true, growsNote: false, closing: .init(plural: PluralForm.Form(text: "Löffel"), nounClass: nil, alternates: [], note: nil), otherWord: nil
            ), surface: .review)
            Spacer(minLength: 0)
        }
    }
}
