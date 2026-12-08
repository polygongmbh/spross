import AVFoundation
import SprossKern

/// The audio session's category, which decides whether the ring/silent switch silences a sound:
/// `.ambient` obeys it, `.playback` does not, and no API reads its position.
/// A sound the learner asked for plays under `.playback`, one the app fires by itself under `standing`,
/// which is `.playback` only while reading aloud is switched on by hand.
/// Each word holds the session only while it sounds (`beginWord`), ducking other audio under `.playback`.
@MainActor
enum AudioSession {

    /// The category for sounds the app fires by itself.
    private(set) static var standing: AVAudioSession.Category = .ambient

    /// Sets the standing category synchronously, before anything builds an audio graph:
    /// the session starts out `.soloAmbient`, which stops other apps' audio once anything activates it,
    /// and a session not yet active takes a category at once.
    static func prime() {
        try? AVAudioSession.sharedInstance().setCategory(standing)
    }

    /// Applies the read-aloud setting's category at once, so a mid-session change reaches the next word.
    static func adopt(_ setting: ReadAloud) {
        standing = setting == .on ? .playback : .ambient
        use(standing)
    }

    /// Before an autoplay or a feedback chime.
    static func useStanding() { use(standing) }

    /// Before a probe, which plays through the silent switch.
    static func useExplicit() { use(.playback) }

    /// Whether a word holds the session, from `beginWord` to `endWord`.
    private static var holding = false
    /// The word waiting on the activation `beginWord` queued, and which one it waits on.
    private static var waiting: (token: Int, play: @MainActor () -> Void)?
    private static var tokens = 0

    /// Readies the session for one word, then calls `play`, the way a navigation prompt does:
    /// the category is set and the session activated off the main thread,
    /// so no activation lands on a transition that carries the keyboard.
    /// Under `.playback` the word ducks music and pauses spoken audio until `endWord`;
    /// under `.ambient` it mixes, as that category cannot duck.
    static func beginWord(explicit: Bool, then play: @escaping @MainActor () -> Void) {
        guard !listening else {
            play()
            return
        }
        holding = true
        tokens += 1
        let token = tokens
        waiting = (token, play)
        let category = explicit ? .playback : standing
        change { session in
            if category == .playback {
                try? session.setCategory(.playback, mode: .voicePrompt,
                                         options: [.duckOthers, .interruptSpokenAudioAndMixWithOthers])
            } else {
                try? session.setCategory(category, mode: .default, options: [])
            }
            try? session.setActive(true)
            DispatchQueue.main.async { MainActor.assumeIsolated { resume(token) } }
        }
    }

    /// Hands the session back once the word is over: ducked music comes back up and paused audio resumes.
    /// The caller stops its engine first, as running I/O refuses deactivation.
    static func endWord() {
        guard holding else { return }
        holding = false
        waiting = nil
        let standing = standing
        change { session in
            try? session.setActive(false, options: .notifyOthersOnDeactivation)
            try? session.setCategory(standing, mode: .default, options: options(for: standing))
        }
    }

    private static func resume(_ token: Int) {
        guard let waiting, waiting.token == token else { return }
        self.waiting = nil
        waiting.play()
    }

    /// Whether the volume is too low to hear a word (kern `isVolumeLow`), for `VolumeHint`;
    /// it never withholds a sound.
    static var volumeIsLow: Bool {
        SprossKern.isVolumeLow(fraction: Double(AVAudioSession.sharedInstance().outputVolume))
    }

    /// Whether a listening run currently owns the session.
    private static var listening = false

    /// The listening run takes the audio over: `.playback` in `.spokenAudio` mode without `.mixWithOthers`,
    /// so other audio stops (`docs/audio.md`).
    /// Activated by hand, as background audio with the screen locked needs an active session.
    static func useListening() {
        guard !listening else { return }
        listening = true
        holding = false
        waiting = nil
        change { session in
            try? session.setCategory(.playback, mode: .spokenAudio, options: [])
            try? session.setActive(true)
        }
    }

    /// Reactivates the run's session after an interruption, which keeps the category but ends the activation.
    static func resumeListening() {
        guard listening else { return }
        change { try? $0.setActive(true) }
    }

    /// Hands the audio back: `notifyOthersOnDeactivation` lets interrupted audio resume,
    /// and the standing category returns for the next sound.
    static func endListening() {
        guard listening else { return }
        listening = false
        let standing = standing
        change { session in
            try? session.setActive(false, options: .notifyOthersOnDeactivation)
            try? session.setCategory(standing, options: options(for: standing))
        }
    }

    /// `.playback` gets `.mixWithOthers` so a chime does not stop other audio;
    /// `.ambient` mixes already and rejects the option.
    private nonisolated static func options(for category: AVAudioSession.Category)
        -> AVAudioSession.CategoryOptions {
        category == .playback ? [.mixWithOthers] : []
    }

    private static func use(_ category: AVAudioSession.Category) {
        // why: a sound fired during a run or a word would otherwise change the session under it.
        guard !listening, !holding else { return }
        change { session in
            let wanted = options(for: category)
            // why: a redundant set still posts a route change.
            guard session.category != category || session.categoryOptions != wanted else { return }
            try? session.setCategory(category, options: wanted)
        }
    }

    /// Changes to the session run in call order on one serial queue, off the main thread:
    /// setting a category on an active session or activating it blocks until the system answers.
    private nonisolated static let queue = DispatchQueue(label: "spross.audio-session", qos: .userInitiated)

    private nonisolated static func change(_ body: @escaping @Sendable (AVAudioSession) -> Void) {
        queue.async { body(.sharedInstance()) }
    }
}

// MARK: - ReadAloud

/// What autoplay does right now (`Pronouncer.readAloud`).
enum ReadAloud {
    /// Reads aloud, and the silent switch may silence it: the default.
    case followsPhone
    /// Silenced in the app.
    case off
    /// Reads aloud through the silent switch too.
    case on
}

extension ReadAloud {

    /// Whether the launch argument `-readAloud off` (`xsim -- -readAloud off`) mutes this launch;
    /// only the argument domain is read, so nothing it sets is stored.
    static var mutedByLaunchArgument: Bool {
        let arguments = UserDefaults.standard.volatileDomain(forName: UserDefaults.argumentDomain)
        return arguments["readAloud"] as? String == "off"
    }
}

// MARK: - VoiceSource

/// Which voice says a target word: a bundled recording where one matches, or the synthesizer.
/// Stored per target language, since how the system voice compares with the recordings differs by language;
/// a language with no voice is never offered the choice.
enum VoiceSource: String {
    /// The default: recordings first, the synthesizer for the rest.
    case recordings
    /// The synthesizer for everything, so every word sounds alike and the article is spoken;
    /// recordings only where the language has no voice.
    case tts
}

extension VoiceSource {

    private static func key(_ language: String) -> String { "voiceSource.\(language)" }

    static func stored(for language: String) -> VoiceSource {
        if let raw = UserDefaults.standard.string(forKey: key(language)),
           let stored = VoiceSource(rawValue: raw) {
            return stored
        }
        return .recordings
    }

    func store(for language: String) {
        UserDefaults.standard.set(rawValue, forKey: Self.key(language))
    }
}
