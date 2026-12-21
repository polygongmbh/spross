import SwiftUI
import SprossKern

extension View {
    /// Commits `draft`'s level in kern's order (`PlacementFlow`) each time `isCommitting` turns true,
    /// wherever a level is asked — setup, a language with no box yet, the settings row:
    /// the check full-screen on the session's own card where the level has one,
    /// then `onAreas` with the line the check ended on where areas are left to start with, else `onDone` with the pick.
    /// `box` is the box the pick lands in, nil for one not opened yet.
    func placementCommit(_ isCommitting: Binding<Bool>, pair: PlacementPair?, box: BoxState? = nil, languageName: String,
                         draft: Binding<PlacementDraft>, coached: Bool = false,
                         onAreas: @escaping (Text?) -> Void, onDone: @escaping (PlacementPick) -> Void) -> some View {
        modifier(PlacementCommitter(isCommitting: isCommitting, pair: pair, box: box, languageName: languageName,
                                    draft: draft, coached: coached, onAreas: onAreas, onDone: onDone))
    }
}

private struct PlacementCommitter: ViewModifier {
    @Binding var isCommitting: Bool
    let pair: PlacementPair?
    let box: BoxState?
    let languageName: String
    @Binding var draft: PlacementDraft
    let coached: Bool
    let onAreas: (Text?) -> Void
    let onDone: (PlacementPick) -> Void

    @Environment(\.locale) private var locale
    @State private var run: PlacementCheckRun?
    @State private var checking = false
    /// The check as it ended, which the areas open on.
    @State private var checked: PlacementCheckStep?

    func body(content: Content) -> some View {
        content
            .onChange(of: isCommitting) { _, now in
                guard now else { return }
                isCommitting = false
                begin()
            }
            // why: the outcome may push the areas or dismiss the presenting sheet, which must wait until the cover has left.
            .fullScreenCover(isPresented: $checking, onDismiss: settle) {
                if let pair, let run {
                    SessionView(check: PlacementCheckSession(
                        pair: pair,
                        run: run,
                        floor: draft.checkFloor(on: pair.ladder),
                        languageName: languageName,
                        coached: coached,
                        onClose: { current in
                            if let current, !current.check.answers.isEmpty {
                                draft.checked(through: current.check.throughArea, answers: current.check.answers, on: pair.ladder)
                                checked = current
                            }
                            checking = false
                        },
                        onFinished: { ended in
                            draft.checked(through: ended.check.throughArea, answers: ended.check.answers, on: pair.ladder)
                            checked = ended
                            checking = false
                        }
                    ))
                    .tint(Theme.colors.accent)
                    .environment(\.locale, locale)
                    .measuresWindowPanes()
                }
            }
    }

    private func begin() {
        guard let pair else { return }
        checked = nil
        switch PlacementFlow(ladder: pair.ladder, box: box).afterLevel(level: draft.level) {
        case .check:
            guard let target = pair.catalog.languages[pair.target],
                  let source = pair.catalog.languages[pair.source] else { return settle() }
            run = PlacementCheckRun(cards: pair.cards, target: target, source: source)
            checking = true
        case .areas:
            onAreas(nil)
        default:
            onDone(draft.pick(on: pair.ladder))
        }
    }

    private func settle() {
        guard let pair else { return }
        if PlacementFlow(ladder: pair.ladder, box: box).afterCheck(throughArea: draft.throughArea) == .areas {
            onAreas(resultLine)
        } else {
            onDone(draft.pick(on: pair.ladder))
        }
    }

    /// What the check ended on, over the areas.
    private var resultLine: Text? {
        guard let checked, let run else { return nil }
        guard let through = checked.check.throughArea, let pair else { return Text("placement.check.resultNone") }
        let area = pair.naming.title(area: through)
        let words = run.wordsThrough(step: checked).counted(locale)
        return checked.check.capped
            ? Text("placement.check.resultCapped \(area) \(words)")
            : Text("placement.check.result \(area) \(words)")
    }
}
