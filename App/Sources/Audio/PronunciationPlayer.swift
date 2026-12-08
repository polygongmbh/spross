import AVFoundation
import SprossKern

/// Plays one bundled recording at a time, under the catalog's ANALYSIS INDEX:
/// `gainDb` decibels from the analysis target, `leadMs` of dead air to skip at
/// its head, and `endMs` where its speech has ended.
///
/// why an engine and not `AVAudioPlayer`: what ships is the untouched Commons
/// transcode — re-encoding it is an adaptation under BY-SA — so the loudness
/// the packs never agreed on is corrected HERE, at playback, out of our own
/// measurement of those bytes. The uk letters need up to +20 dB of it, and
/// `AVAudioPlayer.volume` only ever attenuates; it cannot start a file late
/// either. So: one player node through a noise gate and one EQ into the main
/// mixer, and nothing else.
///
/// The audio session's CATEGORY is chosen per fire (`AudioSession`) — that is
/// the only lever over the ring/silent switch — and the main thread never
/// activates it by hand: `setActive` is synchronous, and the review loop cannot
/// afford a hitch on a transition that carries the keyboard. Activation is
/// implicit — starting the engine performs it, see `warmUp(url:)` for where the
/// first one is paid — except for a ducking word, whose activation
/// `AudioSession.prepare` makes off the main thread.
@MainActor
final class PronunciationPlayer {

    /// How often one word may be put back. A tap costs one rebuild; a second is
    /// a device changing route under a learner, and a third is a fight nobody
    /// wins by restarting.
    private static let rearmLimit = 2

    private let engine = AVAudioEngine()
    private let node = AVAudioPlayerNode()
    private let equalizer = AVAudioUnitEQ()
    /// A downward expander ahead of the EQ, so its threshold is the raw `gate` as measured.
    private let gate = AVAudioUnitEffect(audioComponentDescription: AudioComponentDescription(
        componentType: kAudioUnitType_Effect, componentSubType: kAudioUnitSubType_DynamicsProcessor,
        componentManufacturer: kAudioUnitManufacturer_Apple, componentFlags: 0, componentFlagsMask: 0))
    /// The ONE format the graph is wired in. An effect that is already running
    /// refuses to be re-wired into another one (`-10868`), so the wiring is
    /// fixed and the player node converts each file into it — measured: the
    /// mono warm-up clip arrives at its own level, unchanged. All 1126 shipped
    /// recordings are 44.1 kHz stereo and convert not at all. nil is
    /// unreachable; then nothing ever sounds.
    private let wiring = AVAudioFormat(standardFormatWithSampleRate: 44_100, channels: 2)
    /// What the clip in the air owes back when it ends: a listening beat arms off
    /// it (`Pronouncer.pronounce`), as does the sound probe (§9).
    private var onFinish: (@MainActor () -> Void)?
    /// Which playback a pending completion belongs to — a scheduled segment
    /// calls back after `stop()` as well, and that one answers to nobody.
    private var playback = 0
    private var warmedUp = false
    /// The word in the air, kept whole so it can be put back. The engine's I/O
    /// is rebuilt under us on a route change — headphones, and the category
    /// flip a tap performs (`AudioSession`) — which drops a segment scheduled a
    /// moment earlier without it ever sounding. Re-arming THIS word is what
    /// spares the learner a second tap on it.
    private var pending: Request?
    /// Re-arms spent on `pending` — a rebuild that arrives in a run must not
    /// become a loop of restarts.
    private var rearms = 0

    private struct Request {
        let url: URL
        let gainDb: Double
        /// What the converter's peak ceiling held back from `gainDb` — spent only under a
        /// fade, which is the one thing that opens the headroom again (`fadedGainDb`).
        let capDb: Double
        let leadMs: Int64
        let endMs: Int64
        /// The recording's noise level in dBFS of the raw file; nil plays it ungated.
        let gate: Double?
        /// The listening run's bedtime ramp, applied OVER the analysis index —
        /// see `play(url:gainDb:leadMs:fadeDb:onFinish:)`.
        let fadeDb: Double
        let onFinish: (@MainActor () -> Void)?
    }

    /// Builds the graph and only the graph: nothing here touches the audio
    /// session, so a screen that merely reads the mute flag pays nothing.
    init() {
        guard let wiring else { return }
        engine.attach(node)
        engine.attach(gate)
        engine.attach(equalizer)
        configureGate()
        engine.connect(node, to: gate, format: wiring)
        engine.connect(gate, to: equalizer, format: wiring)
        engine.connect(equalizer, to: engine.mainMixerNode, format: wiring)
        // why: the engine stops itself when its I/O is rebuilt and takes any
        // scheduled segment with it — the word is put back here rather than
        // left for the next one to recover.
        NotificationCenter.default.addObserver(
            forName: .AVAudioEngineConfigurationChange, object: engine, queue: .main
        ) { [weak self] _ in
            MainActor.assumeIsolated { self?.rearm() }
        }
    }

    /// Plays `url` under its analysis index, replacing whatever was sounding.
    /// False when the file will not open or the engine will not run: nothing was
    /// scheduled and `onFinish` will never fire, so the caller decides what stands in.
    ///
    /// `fadeDb` is the one level that is NOT a measurement: kern's bedtime ramp
    /// (`listeningGainDb`), which kern adds to the clamped index and holds at
    /// its own floor (`fadedGainDb`) — the clamp bounds how far a MEASUREMENT
    /// may be trusted and the floor is a level kern chose. 0 everywhere outside
    /// a listening run.
    @discardableResult
    func play(url: URL, gainDb: Double = 0, capDb: Double = 0, leadMs: Int64 = 0, endMs: Int64 = 0,
              gate: Double? = nil, fadeDb: Double = 0,
              onFinish: (@MainActor () -> Void)? = nil) -> Bool {
        rearms = 0
        return play(Request(url: url, gainDb: gainDb, capDb: capDb, leadMs: leadMs, endMs: endMs, gate: gate,
                            fadeDb: fadeDb, onFinish: onFinish))
    }

    /// The expander's shape is kern's (`Playback.GATE_*`); its compressor stage is held
    /// where nothing decoded from a file can reach it, and it adds no gain of its own.
    private func configureGate() {
        let unit = gate.audioUnit
        let set = { (id: AudioUnitParameterID, value: Double) in
            _ = AudioUnitSetParameter(unit, id, kAudioUnitScope_Global, 0, AudioUnitParameterValue(value), 0)
        }
        set(kDynamicsProcessorParam_Threshold, 20)
        set(kDynamicsProcessorParam_HeadRoom, 40)
        set(kDynamicsProcessorParam_OverallGain, 0)
        set(kDynamicsProcessorParam_ExpansionRatio, Playback.shared.GATE_EXPANSION_RATIO)
        set(kDynamicsProcessorParam_AttackTime, Playback.shared.GATE_ATTACK_MS / 1000)
        set(kDynamicsProcessorParam_ReleaseTime, Playback.shared.GATE_RELEASE_MS / 1000)
    }

    private func play(_ request: Request) -> Bool {
        stop()
        let (url, onFinish) = (request.url, request.onFinish)
        guard let file = try? AVAudioFile(forReading: url), file.length > 0, running()
        else { return false }
        pending = request
        let rate = file.processingFormat.sampleRate
        // How far a player may trust the analysis index is kern's (`catalog/Playback.kt`);
        // frames and the EQ's own ±24 dB headroom are this device's business.
        let durationMs = Int64(Double(file.length) / rate * 1000)
        let headMs = Playback.shared.headMs(leadMs: request.leadMs, durationMs: durationMs)
        let stopMs = Playback.shared.stopMs(endMs: request.endMs, headMs: headMs, durationMs: durationMs)
        let head = AVAudioFramePosition(Double(headMs) / 1000 * rate)
        let stop = min(file.length, AVAudioFramePosition(Double(stopMs) / 1000 * rate))
        // why: each recording carries its own noise level — a gated one expands below it,
        // an ungated one passes the unit untouched.
        if let threshold = request.gate {
            AudioUnitSetParameter(gate.audioUnit, kDynamicsProcessorParam_ExpansionThreshold,
                                  kAudioUnitScope_Global, 0, AudioUnitParameterValue(threshold), 0)
        }
        gate.bypass = request.gate == nil
        equalizer.globalGain = Float(fadedGainDb(gainDb: request.gainDb, capDb: request.capDb,
                                                 fadeDb: request.fadeDb))
        self.onFinish = onFinish
        let current = playback
        // why: the callback lands on an audio thread, and everything it
        // reaches — the probe's line included — is the main actor's.
        let done: @Sendable (AVAudioPlayerNodeCompletionCallbackType) -> Void = { [weak self] _ in
            Task { @MainActor in self?.finish(current) }
        }
        // why: a buffer is never converted — one whose format is not the node's raises an
        // exception that aborts the app — so a mismatched one plays as an unfaded segment.
        if stop < file.length, let segment = Self.fadedSegment(file, from: head, to: stop),
           segment.format == node.outputFormat(forBus: 0) {
            node.scheduleBuffer(segment, at: nil, options: [], completionCallbackType: .dataPlayedBack,
                                completionHandler: done)
        } else {
            node.scheduleSegment(file, startingFrame: head, frameCount: AVAudioFrameCount(stop - head),
                                 at: nil, completionCallbackType: .dataPlayedBack, completionHandler: done)
        }
        node.play()
        return true
    }

    /// The frames from `head` to `stop`, their last `Playback.STOP_FADE_MS` ramped to silence —
    /// a stop short of the file lands inside whatever follows the word, and a cut there clicks.
    /// nil where the file will not read; the caller then plays it unfaded.
    private static func fadedSegment(_ file: AVAudioFile, from head: AVAudioFramePosition,
                                     to stop: AVAudioFramePosition) -> AVAudioPCMBuffer? {
        let count = AVAudioFrameCount(stop - head)
        guard let buffer = AVAudioPCMBuffer(pcmFormat: file.processingFormat, frameCapacity: count)
        else { return nil }
        file.framePosition = head
        guard (try? file.read(into: buffer, frameCount: count)) != nil,
              let channels = buffer.floatChannelData else { return nil }
        let frames = Int(buffer.frameLength)
        let fade = min(frames, Int(Double(Playback.shared.STOP_FADE_MS) / 1000 * file.processingFormat.sampleRate))
        for channel in 0..<Int(buffer.format.channelCount) {
            for step in 0..<fade {
                channels[channel][frames - fade + step] *= Float(fade - step) / Float(fade)
            }
        }
        return buffer
    }

    func stop() {
        playback += 1
        onFinish = nil
        pending = nil
        node.stop()
    }

    /// Stops the engine too, so the audio session can be deactivated (`AudioSession.prepare`);
    /// the next word starts it again.
    func release() {
        stop()
        engine.stop()
    }

    /// Puts the word back after the engine's I/O was rebuilt under it. Nothing
    /// pending means nothing was dropped — a rebuild between words is exactly
    /// the case `running()` already covers.
    private func rearm() {
        guard let request = pending, rearms < Self.rearmLimit else { return }
        rearms += 1
        // why: a word that cannot be put back still has to end, or a listening
        // run waiting on it never advances.
        if !play(request) { request.onFinish?() }
    }

    /// Pays the process's FIRST audio-session activation — implicit, on the
    /// main thread, inside `AVAudioEngine.start()` — with an inaudible clip,
    /// so it never lands on a produce reveal with the keyboard up and the
    /// answer field focused (the focus discipline in design.md is fragile
    /// about exactly that moment). The clip runs the whole path, scheduling
    /// and conversion included. Once per process; later calls do nothing.
    func warmUp(url: URL) {
        guard !warmedUp else { return }
        warmedUp = true
        play(url: url)
    }

    /// Whether there is an audio path at all, starting the engine where it is
    /// not running yet. Started, it is LEFT running: stopping it between words
    /// would hand `warmUp`'s activation cost back to the very next card. A
    /// route change (headphones in, or the category a tap raises) stops the
    /// engine on its own — a word already in the air is put back by `rearm()`,
    /// and one that had not started yet finds the engine stopped here.
    private func running() -> Bool {
        guard wiring != nil else { return false }
        // why: an output reporting 0 Hz (no hardware path, as on some simulators) makes
        // scheduling raise and abort; such a device plays nothing instead.
        guard engine.outputNode.outputFormat(forBus: 0).sampleRate > 0 else { return false }
        if engine.isRunning { return true }
        engine.prepare()
        return (try? engine.start()) != nil
    }

    /// One playback's completion, on the main actor — a stale one (a `stop()`
    /// or a newer word has happened since) stays silent.
    private func finish(_ playback: Int) {
        guard playback == self.playback else { return }
        // why: a word that has been heard is not put back by a later rebuild.
        pending = nil
        let finished = onFinish
        onFinish = nil
        finished?()
    }
}
