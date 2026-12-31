import SwiftUI

extension View {
    /// Holds the audio for a run that reads aloud (`AudioSession.holdRun`) while this view is on screen,
    /// the app is active and `reading` stands: whether the run makes a sound by itself right now.
    /// A summary or pause standing in the run's place leaves the audio to others.
    func holdsRunAudio(_ reading: Bool) -> some View {
        modifier(RunAudioHold(reading: reading))
    }
}

private struct RunAudioHold: ViewModifier {
    let reading: Bool
    @State private var holder = UUID()
    @Environment(\.scenePhase) private var scenePhase

    func body(content: Content) -> some View {
        content
            // why: the volume keys stay on the media volume between words and other audio stays ducked
            // until the run ends, mutes or goes to the background.
            .onChange(of: reading && scenePhase == .active, initial: true) { _, hold in
                if hold { AudioSession.holdRun(holder) } else { AudioSession.releaseRun(holder) }
            }
            .onDisappear { AudioSession.releaseRun(holder) }
    }
}
