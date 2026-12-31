import AVFoundation
import SwiftUI
import SprossKern

@main
struct SprossApp: App {
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    init() {
        // why: primed before `Pronouncer.shared` builds its engine, so music playing at launch keeps playing.
        AudioSession.prime()
    }

    var body: some Scene {
        WindowGroup {
            RootView(model: model)
                // why: a challenge link — the site's universal link or the app's own scheme —
                // opens the numbers page with its code entered and accepted.
                .onOpenURL { url in
                    if let code = NumbersChallenge.companion.codeInLink(url: url.absoluteString) {
                        model.pendingChallengeCode = code
                    }
                }
                .onChange(of: scenePhase) { _, phase in
                    // why: leaving the app writes the box, snapshots and all,
                    // so no answered review is ever lost;
                    // returning re-checks the join stamp (source/catalog may
                    // have moved) and refreshes time-derived stats.
                    if phase == .background {
                        model.saveNow()
                    } else if phase == .active {
                        model.handleForeground()
                    }
                }
                // why: a closed round carries the answers another device has not seen yet.
                .onChange(of: model.sessionPresented) { _, shown in
                    if !shown { Task { await model.runSync(.sessionEnd) } }
                }
        }
    }
}
