import AVFoundation
import SprossKern
import UIKit

/// Live speech synthesis for a target form — the fallback branch of
/// pronunciation: bundled recordings are canonical, the synthesizer answers
/// only where none matches.
///
/// Synthesis is LIVE, always. There is no write-to-file path here and there
/// must never be one: the system voices may be spoken, not shipped.
@MainActor
final class Speaker: NSObject {

    private let synthesizer = AVSpeechSynthesizer()
    /// language code → best installed voice, `nil` = looked and found none.
    private var voices: [String: AVSpeechSynthesisVoice?] = [:]
    /// What the utterance in the air owes back when it ends: a listening beat
    /// arms off it (`Pronouncer.pronounce`), as does the sound probe (§9).
    private var onFinish: (@MainActor () -> Void)?

    override init() {
        super.init()
        // why: without this the synthesizer opens a session of its own and
        // answers to nothing the app set — AudioSession's ducking and
        // activation would reach only half the words.
        synthesizer.usesApplicationAudioSession = true
        synthesizer.delegate = self
        // why: a voice installed in Settings while the app slept is invisible
        // to a cached table, and no API announces the download — so the table
        // is dropped on every foreground and rebuilt on the next question.
        NotificationCenter.default.addObserver(
            forName: UIApplication.willEnterForegroundNotification,
            object: nil, queue: .main
        ) { [weak self] _ in
            MainActor.assumeIsolated { self?.voices.removeAll() }
        }
    }

    /// Whether this device can say anything at all in `language` — false for
    /// Swahili on iOS, which has no voice at any quality.
    func canSpeak(language: String) -> Bool { voice(for: language) != nil }

    /// The quality of the voice that would actually answer for `language`, `nil`
    /// where none would. iOS bundles only `.default` (compact) voices; the
    /// `.enhanced` and `.premium` ones are a free download nobody is told
    /// about, and the difference is not subtle — which is what the hint reads.
    func voiceQuality(for language: String) -> AVSpeechSynthesisVoiceQuality? {
        voice(for: language)?.quality
    }

    /// Speaks `text` in `language`; a language with no installed voice is a
    /// silent no-op rather than a wrong-voice reading, and answers false.
    ///
    /// `volume` is the synthesized twin of a recording's gain — 1 is the
    /// system's own level, and only the listening run's bedtime fade ever asks
    /// for less (`listeningGainDb`, turned into a linear factor by its caller).
    @discardableResult
    func speak(_ text: String, language: String, volume: Float = 1,
               onFinish: (@MainActor () -> Void)? = nil) -> Bool {
        guard let voice = voice(for: language) else { return false }
        stop()
        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = voice
        utterance.volume = volume
        self.onFinish = onFinish
        synthesizer.speak(utterance)
        return true
    }

    func stop() {
        onFinish = nil
        synthesizer.stopSpeaking(at: .immediate)
    }

    // MARK: - Voice choice

    private func voice(for language: String) -> AVSpeechSynthesisVoice? {
        if let cached = voices[language] { return cached }
        let resolved = Self.bestVoice(for: language)
        voices[language] = resolved
        return resolved
    }

    /// The voice a bare language code is spoken in. WHICH candidate wins — the
    /// peninsular narrowing for Spanish included — is kern's
    /// (`catalog/VoiceSelection.kt`); enumerating the device's voices and
    /// reading Apple's own quality scale is ours.
    private static func bestVoice(for language: String) -> AVSpeechSynthesisVoice? {
        let installed = AVSpeechSynthesisVoice.speechVoices()
            .filter { !$0.voiceTraits.contains(.isNoveltyVoice) }
        let systemDefault = AVSpeechSynthesisVoice(
            language: VoiceSelection.shared.preferredTag(language: language))?.identifier
        let chosen = VoiceSelection.shared.select(
            language: language,
            candidates: installed.map {
                VoiceSelection.Candidate(languageTag: $0.language,
                                         quality: Int32($0.quality.rawValue),
                                         identifier: $0.identifier,
                                         platformDefault: $0.identifier == systemDefault)
            }
        )
        guard let chosen else { return nil }
        return installed.first { $0.identifier == chosen.identifier }
    }
}

// MARK: - AVSpeechSynthesizerDelegate

extension Speaker: AVSpeechSynthesizerDelegate {
    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer,
                                       didFinish utterance: AVSpeechUtterance) {
        Task { @MainActor [weak self] in
            guard let self else { return }
            let finished = onFinish
            onFinish = nil
            finished?()
        }
    }
}
