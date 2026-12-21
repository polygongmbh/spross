import SwiftUI
import SprossKern

/// Onboarding's last page: the areas to start with under the page's hero, its Start handing the draft's pick to `onStart`.
struct OnboardingAreasPage: View {
    let pair: PlacementPair
    @Binding var draft: PlacementDraft
    /// The line the check ended on, nil where none ran.
    let result: Text?
    let starting: Bool
    let onStart: (PlacementPick) -> Void

    var body: some View {
        PlacementAreaList(pair: pair, areas: PlacementFlow(ladder: pair.ladder, box: nil).startAreas(throughArea: draft.throughArea),
                          selected: draft.startAreas, result: result, onToggle: { draft.toggleStart($0) }) {
            OnboardingHero(emoji: OnboardingPage.areas.emoji, title: "placement.shelf.pick")
                .padding(.vertical, Theme.spacing.md)
        } footer: {
            startButton
        }
        .scrollContentBackground(.hidden)
        .alsoInSystemBar(go: BarAction("onboarding.start", .start, enabled: !starting, action: start))
    }

    private func start() { onStart(draft.pick(on: pair.ladder)) }

    private var startButton: some View {
        Button(action: start) {
            Group {
                if starting {
                    ProgressView().tint(Theme.colors.onAccent)
                } else {
                    Text("onboarding.start")
                }
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(.borderedProminent)
        .controlSize(.large)
        .disabled(starting)
        .padding(.top, Theme.spacing.sm)
    }
}
