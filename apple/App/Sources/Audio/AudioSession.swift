import AVFoundation
import SprossKern

/// The audio session's category: `.playback` for every sound, so words, taps and chimes share the media volume;
/// `.ambient`, the one category the silent switch mutes, plays at the ringer volume.
/// The top bar's read-aloud switch is the app's mute (`docs/audio.md`).
/// A run that reads aloud holds the session from start to end (`holdRun`), ducking other audio for its length;
/// outside a run, each word holds it only while it sounds (`beginWord`).
@MainActor
enum AudioSession {

    /// Sets the category synchronously, before anything builds an audio graph:
    /// the session starts out `.soloAmbient`, which stops other apps' audio once anything activates it,
    /// and a session not yet active takes a category at once.
    static func prime() {
        try? AVAudioSession.sharedInstance().setCategory(.playback, options: idle)
    }

    /// Plays a chime of `duration` seconds via `start`, then hands the session back once it has died away:
    /// `AVAudioPlayer.play()` activates the session on its own and nothing else would end it.
    static func chime(lasting duration: TimeInterval, start: () -> Void) {
        usePlayback()
        start()
        chimes += 1
        chiming = true
        let token = chimes
        Task { @MainActor in
            try? await Task.sleep(for: .seconds(duration + chimeTail))
            // why: a later chime, a word or a run owns the session now and hands it back itself.
            guard token == chimes else { return }
            chiming = false
            guard !listening, !holding, !running else { return }
            handBack()
        }
    }

    private static var chimes = 0
    /// Whether a chime still sounds, or its tail runs.
    private static var chiming = false
    /// How long after a chime the session stays up, so a quick run of answers keeps one activation.
    private static let chimeTail: TimeInterval = 1

    /// Before a chime or a probe.
    static func usePlayback() {
        // why: a sound fired during a run or a word would otherwise change the session under it.
        guard !listening, !holding, !running else { return }
        change { session in
            // why: a redundant set still posts a route change.
            guard session.category != .playback || session.categoryOptions != idle else { return }
            try? session.setCategory(.playback, options: idle)
        }
    }

    /// Whether a word holds the session, from `beginWord` to `endWord`.
    private static var holding = false
    /// The word waiting on the activation `beginWord` queued, and which one it waits on.
    private static var waiting: (token: Int, play: @MainActor () -> Void)?
    private static var tokens = 0

    /// Readies the session for one word, then calls `play`, the way a navigation prompt does:
    /// the category is set and the session activated off the main thread,
    /// so no activation lands on a transition that carries the keyboard.
    /// The word ducks music and pauses spoken audio until `endWord`.
    static func beginWord(then play: @escaping @MainActor () -> Void) {
        guard !listening else {
            play()
            return
        }
        holding = true
        tokens += 1
        let token = tokens
        waiting = (token, play)
        let held = running
        change { session in
            // why: a held run already has the category; activating again revives it after a call ended the activation.
            if !held { setWordCategory(session) }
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
        guard !running else { return }
        handBack()
    }

    /// The screens of reading runs that hold the session, each from its `holdRun` to its `releaseRun`.
    private static var holders: Set<UUID> = []
    private static var running: Bool { !holders.isEmpty }

    /// Holds the session for `holder`, a screen of a run that reads aloud, so the volume keys stay on the media volume
    /// between words and other audio stays ducked, or spoken audio paused, until the last holder's `releaseRun`.
    static func holdRun(_ holder: UUID) {
        guard !listening else { return }
        let held = running
        holders.insert(holder)
        guard !held else { return }
        change { session in
            setWordCategory(session)
            try? session.setActive(true)
        }
    }

    /// Ends `holder`'s hold; the last one hands the session back: ducked music comes back up and paused audio resumes.
    static func releaseRun(_ holder: UUID) {
        guard holders.remove(holder) != nil, !running else { return }
        // why: a screen replacing this one appears in the same pass, before or after it goes, and takes the hold over.
        Task { @MainActor in
            // why: handing the session back stops a chime still sounding, as the summary's cheer does; it hands back itself.
            guard !running, !holding, !listening, !chiming else { return }
            handBack()
        }
    }

    /// The category a word sounds under: ducking music and pausing spoken audio, as a navigation prompt does.
    private nonisolated static func setWordCategory(_ session: AVAudioSession) {
        try? session.setCategory(.playback, mode: .voicePrompt,
                                 options: [.duckOthers, .interruptSpokenAudioAndMixWithOthers])
    }

    /// Deactivates and restores the mixing category for the next sound.
    private static func handBack() {
        change { session in
            try? session.setActive(false, options: .notifyOthersOnDeactivation)
            try? session.setCategory(.playback, mode: .default, options: idle)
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
        holders = []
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
    /// and the mixing category returns for the next sound.
    static func endListening() {
        guard listening else { return }
        listening = false
        change { session in
            try? session.setActive(false, options: .notifyOthersOnDeactivation)
            try? session.setCategory(.playback, options: idle)
        }
    }

    /// Between words: `.mixWithOthers`, so a chime does not stop other audio.
    private nonisolated static let idle: AVAudioSession.CategoryOptions = [.mixWithOthers]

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
    /// Reads aloud: the default.
    case on
    /// Silenced in the app.
    case off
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
