import SprossKern
import SwiftUI

// MARK: - Streak line

/// The score line above the card: which Sprosse the run stands on and how long
/// the answer streak is, or a timed run's clock and score in the streak's place. The record stays off it — a record is named where it
/// falls, on the pause and the result tile, never counted mid-run.
struct DrillStreakLine: View {
    /// The Sprosse, worded by the drill that owns it — a digit count reads
    /// differently from a plain Sprosse. nil where a run has one Sprosse only.
    var sprosse: Text?
    /// A timed run's clock and score, standing after the Sprosse; empty elsewhere.
    var timed: [Text] = []
    /// nil where the run is scored rather than streaked.
    let answerStreak: Int?
    @Environment(\.locale) private var locale

    var body: some View {
        text
            .font(Theme.typography.headline)
            .foregroundStyle(answerStreak ?? 0 > 0 ? Theme.colors.accent : Theme.colors.textSecondary)
            .monospacedDigit()
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
            .animation(.easeOut(duration: 0.2), value: answerStreak)
            // why: the Sprosse and the streak are the eye's; a timed run's clock and score are
            // what a screen reader keeps.
            .accessibilityLabel(timed.joined(separator: ", ") ?? Text(verbatim: ""))
            .accessibilityHidden(timed.isEmpty)
    }

    /// Composed as `Text` (not a joined String) so each part localizes via the
    /// environment locale with catalog plural handling.
    private var text: Text {
        var parts: [Text] = []
        if let sprosse { parts.append(sprosse) }
        parts += timed
        if let answerStreak { parts.append(Text("trainer.run.streak \(answerStreak.counted(locale))")) }
        return parts.joined() ?? Text(verbatim: "")
    }
}

// MARK: - The way out, offered where it is wanted

/// "Fertig", under the button that goes on. Between the pauses kern calls
/// (`DrillPacing`) an endless run has no end of its own, so the offer is tied to the one moment a learner is actually weighing it: the
/// SECOND miss in a row. One miss is what a drill is made of; two is where
/// carrying on stops feeling like a choice, and the corner ✕ reads as abandoning
/// something rather than finishing it. The same word the session summary stops
/// on — where it sits says "for now", so the words need not.
struct DrillStopOffer: View {
    let action: () -> Void

    var body: some View {
        Button("common.done", action: action)
            .secondaryAction()
            .transition(.opacity)
    }
}

// MARK: - What a closed run leaves behind

/// The whole of what a finished run has to say. It travels back to the overview
/// that started it rather than filling a screen of its own: three figures do not
/// earn a page, and a page they do not earn is one more ✕ between the learner
/// and the next run.
struct DrillRunResult: Equatable {
    /// The figures, and whether they earn a report and the cheer — kern's.
    let summary: DrillRunSummary
    /// What was drilled — the exercise's own name (chrome), since a page can host several.
    let title: LocalizedStringKey
    /// The memory topic this run made larger, offered under the figures.
    var next: NextStep.Play?
    /// Each close its own value, so two runs with the same figures still read as two closes.
    let id = UUID()
}

extension EnvironmentValues {
    /// Opens the memory game on a topic, from wherever a run's result stands; Home provides it.
    @Entry var playTopic: PlayTopicAction?
}

struct PlayTopicAction {
    let play: (MemoryTopic) -> Void
    func callAsFunction(_ topic: MemoryTopic) { play(topic) }
}

/// The one step offered where a run or a board ends (`NextStep`), beside the usual buttons.
struct NextStepButton: View {
    let title: Text
    /// The pairs the step adds to a memory topic; 0 says nothing about them.
    let opens: Int
    let action: () -> Void

    var body: some View {
        VStack(spacing: Theme.spacing.xs) {
            Button(action: action) { title }
                .secondaryAction()
            if opens > 0 {
                Text("next.pairs \(opens)")
                    .font(Theme.typography.caption)
                    .foregroundStyle(Theme.colors.textSecondary)
            }
        }
    }
}

/// The result as the overview wears it: one tile above the picks, where the
/// button that starts the next run already is.
struct DrillResultTile: View {
    let result: DrillRunResult
    /// Among every drill's chips (the hub), the run's own icon names it in place of its title.
    var onHub = false
    @Environment(\.locale) private var locale
    @Environment(\.playTopic) private var playTopic

    private var summary: DrillRunSummary { result.summary }

    var body: some View {
        VStack(spacing: Theme.spacing.md) {
            figures
            if let next = result.next, let playTopic {
                NextStepButton(title: Text.concat(Text(verbatim: "🃏 "), Text("memory.title"), Text(verbatim: " · "),
                                                  Text(LocalizedStringKey(next.topic.titleKeyName))),
                               opens: Int(next.opens)) { playTopic(next.topic) }
            }
        }
        .panelSurface(Theme.colors.surfaceTint)
    }

    private var figures: some View {
        HStack(alignment: .center, spacing: Theme.spacing.lg) {
            Text(verbatim: emoji)
                .font(.system(size: 40)) // card-parity: the tile's own glyph, not a card prompt
                .sway(angle: 4, period: 3.4)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text("trainer.result.tasksDone \(Int(summary.done))")
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.textPrimary)
                if let highlight = summary.highlight {
                    highlightLine(highlight)
                        .font(Theme.typography.caption)
                        .foregroundStyle(Theme.colors.textSecondary)
                }
                if let timed = summary.timed {
                    Text("trainer.run.score \(Int(timed.score))")
                        .font(Theme.typography.caption)
                        .foregroundStyle(Theme.colors.textPrimary)
                    if let verdict = verdictLine(timed) {
                        verdict
                            .font(Theme.typography.caption)
                            .foregroundStyle(Theme.colors.accent)
                    }
                    if let reply = timed.replyCode, let link = timed.replyLink {
                        ShareLink(item: message(score: Int(timed.score), link: link)) {
                            Label { Text("trainer.challenge.send \(reply)") }
                                icon: { Image(systemName: "square.and.arrow.up") }
                        }
                        .font(Theme.typography.caption)
                    }
                }
                if summary.newRecord {
                    Text("trainer.result.newRecord")
                        .font(Theme.typography.caption)
                        .foregroundStyle(Theme.colors.accent)
                }
            }
            Spacer(minLength: 0)
            if onHub, let icon = summary.drill?.emoji {
                Text(verbatim: icon)
                    .font(.system(size: 30)) // card-parity: the hub chip's own glyph size
                    .accessibilityLabel(Text(result.title))
            } else {
                Text(result.title)
                    .font(Theme.typography.caption)
                    .foregroundStyle(Theme.colors.textSecondary)
            }
        }
        // why: one VoiceOver stop, unless a share button must stay reachable.
        .accessibilityElement(children: summary.timed?.replyCode == nil ? .combine : .contain)
    }

    /// Kern's highlight in the string table's words — a Sprosse in one of the pause's phrasings.
    private func highlightLine(_ highlight: DrillHighlight) -> Text {
        let value = highlight.value.counted(locale)
        switch highlight.kind {
        case .streak: return Text("trainer.result.bestStreak \(value)")
        case .sprosse:
            // why: the key is built as a STRING and only then wrapped, as `DrillPauseView` does.
            let key = "trainer.pause.sprosse.\(Int(highlight.line(count: 3))) %@"
            return Text(String(format: NSLocalizedString(key, comment: ""), value))
        }
    }

    /// How the score stands against the one a challenge's code arrived with.
    private func verdictLine(_ timed: TimedOutcome) -> Text? {
        guard let verdict = timed.verdict,
              let theirs = timed.challenge?.opponentScore.map({ Int(truncating: $0) }) else { return nil }
        switch verdict {
        case .won: return Text("trainer.challenge.won \(theirs)")
        case .tied: return Text("trainer.challenge.tied \(theirs)")
        case .lost: return Text("trainer.challenge.lost \(theirs)")
        }
    }

    /// The share text, resolved by hand against the chrome locale.
    private func message(score: Int, link: String) -> String {
        let format = ChromeStrings.string("trainer.challenge.message %lld %@", locale: locale)
        return String(format: format, score, link)
    }

    /// The face of the Sprosse kern says the run reached.
    private var emoji: String {
        switch summary.milestone {
        case .trophy: return "🏆"
        case .cheer: return "🎉"
        case .effort: return "💪"
        case .sprout: return "🌱"
        }
    }
}

// MARK: - Previews

#Preview("Result tile · record") {
    VStack(spacing: Theme.spacing.lg) {
        DrillResultTile(result: DrillRunResult(
            summary: DrillRunSummary(done: 17, bestAnswerStreak: 12, newRecord: true, timed: nil,
                                     drill: nil, peak: nil, newSprosse: false),
            title: "trainer.drill.numbers"))
        DrillResultTile(result: DrillRunResult(
            summary: DrillRunSummary(done: 9, bestAnswerStreak: 3, newRecord: false, timed: nil,
                                     drill: nil, peak: 4, newSprosse: true),
            title: "trainer.drill.letters"))
    }
    .padding(Theme.spacing.xl)
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .background(Theme.colors.background)
}

#Preview("Streak line") {
    VStack(spacing: Theme.spacing.xl) {
        DrillStreakLine(sprosse: Text("trainer.sprosse \(7.formatted())"), answerStreak: 0)
        DrillStreakLine(sprosse: Text("numbers.sprosse \(5)"), answerStreak: 7)
        DrillStreakLine(answerStreak: 3)
    }
    .padding(Theme.spacing.xl)
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .background(Theme.colors.background)
}

// MARK: - The Sprosse circle

/// How a Sprosse circle wears kern's `SprosseMark`: reached in ocean, cleared in
/// forest. Untouched differs by SHAPE too: an outline against two fills.
extension SprosseMark {
    var color: Color {
        switch self {
        case .untouched: return Theme.colors.textSecondary
        case .reached: return Theme.colors.teal
        default: return Theme.colors.success
        }
    }
}

/// A Sprosse's number in its circle — the mark on every ladder row. The letters
/// ladder wears it per stage: forest where a run climbed the stage off clean,
/// filled on the stage its run opens on.
struct SprosseCircle: View {
    let number: Int
    let mark: SprosseMark

    var body: some View {
        Image(systemName: mark == .untouched ? "\(number).circle" : "\(number).circle.fill")
            .font(.title3)
            .foregroundStyle(mark.color)
    }
}
