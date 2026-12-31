import Foundation
import Observation
import SprossKern

/// A failure worth showing as error chrome on Home. The model names the
/// case only — the view localizes it (`HomeView`), so the message follows
/// the known-language chrome locale like every other string.
enum LoadFailure: Equatable {
    /// The bundled catalog folder is missing from the app bundle.
    case catalogMissing
    /// The stored/requested (source, target) pair is not in the catalog.
    case unknownProfile(source: String, target: String)
    /// Box load or bootstrap threw; carries the system error description.
    case contentUnavailable(reason: String)
    /// Destructive reset threw; carries the system error description.
    case resetFailed(reason: String)
}

/// The observable app model: owns the `BoxState` of the selected profile
/// (source = known language, target = learning language), persistence,
/// statistics, and the running session.
///
/// Time discipline: THIS layer injects `Date()` / the device time zone into
/// SprossKern as epochMillis + tzId — Kern never self-times.
@MainActor
@Observable
final class AppModel {

    enum Phase: Equatable {
        case loading
        case onboarding
        case ready
    }

    private(set) var phase: Phase = .loading
    /// Set for the span of `activate()` — a source/target switch re-joins the
    /// catalog and re-walks the whole box, which takes a beat. The Box screen
    /// shows this as a spinner on the language pickers rather than blocking
    /// input, since `box` itself stays on the outgoing language until the new
    /// one is fully ready (see `activate`).
    private(set) var switchingLanguage = false
    /// The whole session run — queue, tallies, and THE BOX (`SessionRun`).
    /// Settable across the model's extensions; every write goes through a
    /// reduction or `box` below.
    var run: SessionRunState?
    /// What stands written in the word form right now (`OwnWordFormView`).
    ///
    /// Held here rather than in the sheet: iOS is free to tear a backgrounded sheet's
    /// views down, and a draft kept in their `@State` goes down with them — the learner
    /// answers a message and comes back to an empty form. The model outlives any screen.
    var ownWordDraft: OwnWordDraft?
    private(set) var stats: BoxStatistics?
    /// Where every card stands on the growth ladder —
    /// what the Trees picture is drawn from.
    /// Cached beside `stats` rather than derived on read:
    /// it is one entry per card in the join,
    /// and Home would otherwise rebuild it every redraw.
    private(set) var growth: [CardGrowth] = []
    /// Everything the Home screen asks kern for, taken in one pass — see
    /// `HomeStanding`; nil before a box exists. Cached for the same reason
    /// `growth` is, and more so: two of its answers each compose a whole round.
    private(set) var home: HomeStanding?
    /// One tree per area, as the Trees picture draws them.
    /// Derived from `growth`,
    /// so it is rebuilt with it rather than per redraw.
    private(set) var trees: [AreaGrowth] = []
    /// The fortnight the activity strip shows, refreshed with the rest.
    private(set) var activity: [ActivityDay] = []
    /// The Box browser's shelves, in manifest order. Derived from `stats`, and
    /// the screen reads it three times per redraw.
    private(set) var areaGroupSections: [AreaGroupSection] = []
    /// What each shelf's two queue controls would do, every area at once
    /// (`BoxBrowser.shelfCounts`) — one answer per shelf is a walk of the whole
    /// box, and the browser draws both numbers on every one of them.
    private(set) var shelves: [String: ShelfCounts] = [:]
    /// Whether ANY word in the box can be said aloud on this device — the gate
    /// on the box's tap-to-hear hint. Where the target language has no device
    /// voice this is a walk of every card asking the catalog for a recording,
    /// so it is answered when the join or the device's voices can move, never per redraw.
    private(set) var anyWordAudible = false
    /// What the catalog offers this pair beyond its cards, resolved per profile.
    private(set) var pairContent = PairContent.none

    /// Each area's numbers by name. `BoxStatistics.areas` is a LIST, so finding
    /// one area in it is a scan — and both the browser and the Trees picture do it once
    /// per area, which is the same scan squared.
    private(set) var areaStatsByName: [String: AreaStatistics] = [:]
    /// How many cards the join holds. `box.cards` is a Kotlin map, so reading
    /// `.count` off it carries the whole thing across the bridge.
    private(set) var cardTotal = 0
    /// Each shelf's cards in seed order. One shelf's answer filters and sorts the
    /// whole box, so grouping them all at once costs what a single shelf does.
    private(set) var cardsByArea: [String: [Card]] = [:]
    /// Which box-drawn drills the box can ask at all — the hub's chips and Home's
    /// suggestion read them on every redraw, and each is a sweep of the box.
    private(set) var boxDrills = BoxDrills()
    /// The typed-answer grader over the whole join, held until the box moves.
    /// Building it walks every card's accepted forms through the normalizer, so
    /// a session that rebuilt it per card paid for the entire join on every
    /// answer; `refreshStats()` drops it wherever the join or the language can
    /// have changed, and the next turn rebuilds it against the box standing then.
    // why: ignored by Observation — it is filled in on a READ, and a stored
    // property written during a view's body would invalidate that body.
    @ObservationIgnored var cachedProduceGrader: CatalogAnswerGrader?
    /// The card the run stands on, with the box it was read from: reading one card
    /// out of the join copies the whole map across, and the session screen asks on
    /// every redraw. A new box is a new object, so an answer is what refreshes it.
    // why: ignored by Observation for the same reason as the grader above.
    @ObservationIgnored var cachedCurrentCard: (box: BoxState, card: Card)?
    /// The last listening run, closed, with what it was dealt from: reopened
    /// soon enough it is taken up again rather than dealt anew (`ListeningRun.resumes`).
    // why: ignored by Observation — no screen reads it, only the next run.
    @ObservationIgnored var keptListening: (run: ListeningRunState, from: ListeningAvailability)?
    /// Settable internally only so AppModel+Queries can report reset failures.
    var loadFailure: LoadFailure?
    private(set) var catalog: Catalog?
    // why: ignored by Observation — only `fetchRecordings` reads it, to run one fetch at a time.
    @ObservationIgnored private var fetchingRecordings = false

    /// The stored document, as a window onto the run: a reduction carries the
    /// box it answered against, so the two can never disagree about which state
    /// the next answer applies to.
    var box: BoxState? {
        get { run?.box }
        set {
            guard let newValue else { run = nil; return }
            run = run.map { SessionRun.shared.withBox(state: $0, box: newValue) }
                ?? SessionRun.shared.idle(box: newValue)
        }
    }

    // MARK: Session presentation (iOS-only; the run itself lives in `run`)

    var sessionPresented = false
    /// Whether a round still owes the learner the three lines that teach it
    /// (`SessionCoach`). Armed when onboarding opens that round, cleared when it closes,
    /// and in memory only — an app killed in between is simply back without the coaching.
    var coachPending = false
    /// Whether that round still owes its one rules aside (`Coaching.promptLine`) —
    /// armed with the coaching, spent by the first card that carries it.
    var coachRulesOwed = false
    /// A challenge code a link opened the app with, until the numbers page takes it.
    var pendingChallengeCode: String?
    /// The feature tour sheet standing over Home, nil when closed (`AppModel+Tour`).
    var tourPage: FeatureTourPage?
    private(set) var autostartSession = false
    /// DEBUG hook: `-uitest-screen box` or `settings` opens that tab after launch,
    /// `finish` jumps a fresh session to its finish screen.
    private(set) var uitestScreen: String?
    #if DEBUG
    /// DEBUG hook: `-uitest-screen finish` parks a fresh run on its summary
    /// without answering anything — a step the reducer has no intent for,
    /// because nothing but a test ever asks for it.
    var uitestFinished = false
    var uitestTreesAge: Double? {
        UserDefaults.standard.object(forKey: "uitest-trees") == nil
            ? nil : UserDefaults.standard.double(forKey: "uitest-trees")
    }
    var uitestGrownAge: Double? {
        UserDefaults.standard.object(forKey: "uitest-grown") == nil
            ? nil : UserDefaults.standard.double(forKey: "uitest-grown")
    }
    #endif

    let store: BoxStore
    /// Answers per day from every OTHER target-language box on disk — the box's
    /// streak is one commitment across every language the learner studies, not
    /// one per language (`mergeAnswerDays`). Reloaded whenever `activate`
    /// switches languages; a per-answer disk read for every OTHER language's box
    /// would be wasteful since those files only change while THEY are the active target.
    private(set) var otherLanguagesAnswerDays: [String: KotlinInt] = [:]
    /// Watch sync bridge (PhoneConnectivity.swift): snapshot down, events up.
    let watchBridge = PhoneConnectivity()
    /// The sync account and what the Sync section shows (`AppModel+Sync`).
    let sync = SyncState()
    static let sourceLanguageKey = "sourceLanguage"
    static let targetLanguageKey = "targetLanguage"

    init(store: BoxStore = BoxStore()) {
        self.store = store
    }

    // MARK: - Profile

    /// What to call the learner, or nil where no name was given — what the greeting knows
    /// about who it greets, kept per person and not per pair (`LearnerProfile`).
    private(set) var learnerName: String? = LearnerProfile.name

    /// Blank clears it: the store trims, and an empty name is simply no name.
    func setLearnerName(_ raw: String?) {
        LearnerProfile.name = raw
        learnerName = LearnerProfile.name
    }

    // MARK: - Launch

    func start() async {
        startWatchBridge()
        var sourceOverride: String?
        var targetOverride: String?
        #if DEBUG
        // UI-test hooks: `-uitest-source de -uitest-target sw` skips onboarding
        // with that profile, `-uitest-autostart 1` opens the session after launch.
        let defaults = UserDefaults.standard
        sourceOverride = defaults.string(forKey: "uitest-source")
        targetOverride = defaults.string(forKey: "uitest-target")
        autostartSession = defaults.bool(forKey: "uitest-autostart")
        uitestScreen = defaults.string(forKey: "uitest-screen")
        #endif

        guard let catalog = await BundleCatalogSource.load() else {
            loadFailure = .catalogMissing
            phase = .ready
            return
        }
        self.catalog = catalog

        let storedTarget = UserDefaults.standard.string(forKey: Self.targetLanguageKey)
        guard let target = targetOverride ?? storedTarget else {
            phase = .onboarding
            return
        }
        let storedSource = UserDefaults.standard.string(forKey: Self.sourceLanguageKey)
        let source = sourceOverride ?? storedSource ?? defaultSource
        await activate(source: source, target: target)
        if autostartSession, hasRound {
            startSession()
        }
        #if DEBUG
        // UI-test hook: `-uitest-screen finish` opens a session and jumps
        // straight to its finish screen (confetti/cheer/exit buttons).
        if uitestScreen == "finish", hasRound {
            startSession()
            uitestFinished = true
        }
        #endif
    }

    /// The end of the ONLY first-run path — the pick, then the round it was made for.
    /// Not `activate`, which every later language change goes through too: a switch in
    /// the box's settings must not raise a session over the screen you were reading.
    /// `placement` is the level the pair's page asked; nil where it did not ask.
    func completeOnboarding(source: String, target: String, placement: PlacementPick?) async {
        await activate(source: source, target: target, placement: placement)
        // why: the picker is the last question the app asks. Landing on Home to press
        // one more button makes the first round something you have to go and find — and
        // the coaching arms with that round, never ahead of a round nothing can open.
        // A completed assessment's answers are already booked as reviews and count as that first round.
        if hasRound && PlacementFlow.companion.opensFirstRound(checkAnswers: placement?.answers ?? []) {
            coachPending = true
            coachRulesOwed = true
            startSession()
        }
    }

    /// Load the target's box from disk and open it on the catalog join
    /// (`BoxEngine.open`). A `placement` seeds a box the device did not hold; an existing box opens untouched.
    func activate(source: String, target: String, placement: PlacementPick? = nil) async {
        // why: a debounced save may still be holding the box being left behind,
        // and loading another target replaces it — `swapLanguages` promises the
        // outgoing box is on disk, so write it before believing that.
        try? await store.flush()
        guard let catalog, catalog.languages[source] != nil,
              catalog.languages[target] != nil, source != target else {
            loadFailure = .unknownProfile(source: source, target: target)
            phase = .ready
            return
        }
        switchingLanguage = true
        do {
            let saved = try await store.load(target: target)
            // why: joining the catalog and replaying the logs are the two heaviest
            // things a launch does — every card in the profile built, every answer
            // ever given re-applied — and neither needs this actor.
            let opened = await Task.detached {
                BoxEngine.shared.open(saved: saved,
                                      cards: catalog.join(source: source, target: target),
                                      joinStamp: JoinStamp(source: source, target: target,
                                                           catalogFingerprint: catalog.fingerprint))
            }.value
            var state = opened.box
            if saved == nil, let placement { state = Self.placed(state, placement) }
            #if DEBUG
            // UI-test hook: `-uitest-grown 0.6` grows the box to that age with real schedules
            // (`SampleBox`), so the Box screens show a grown box; saved like any answer.
            if let age = uitestGrownAge {
                state = SampleBox.shared.grown(state: state, age: age, nowEpochMillis: Date().epochMillis)
            }
            #endif
            // why: resolved before `box` is published, so the Box screen's first
            // render of the new language already carries matching stats/areas —
            // an `await` between the two let SwiftUI draw the new box against the
            // outgoing language's derived state, which is what jumbled its scroll.
            await reloadOtherLanguagesAnswerDays(excluding: target)
            box = state
            refreshTrainerContent()
            refreshStats()
            refreshAudibility()
            try await store.saveNow(state: state, scope: opened.save)
            UserDefaults.standard.set(source, forKey: Self.sourceLanguageKey)
            UserDefaults.standard.set(target, forKey: Self.targetLanguageKey)
            loadFailure = nil
            applyWatchAnswers([])
            pushWatchSnapshot()
            recomposeSessionIfStale()
            phase = .ready
            // why: a new pair may lack its recordings; they download behind the voice.
            Task { await fetchRecordings() }
        } catch {
            loadFailure = .contentUnavailable(reason: error.localizedDescription)
            phase = .ready
        }
        switchingLanguage = false
    }

    /// Scene became active: the box file may predate a catalog/profile change.
    func handleForeground() {
        recomposeSessionIfStale()
        refreshStats()
        // why: a voice installed in Settings while the app slept can make the
        // box audible; nothing else that moves the box changes this answer.
        refreshAudibility()
        // why: a day turned since the last save drops what it already answered,
        // and a permission changed in the system settings shows on the row.
        replanReminders()
        Task { await ReminderStanding.shared.refreshAllowed() }
        // why: a pack download that failed earlier is retried each time the app comes back.
        Task { await fetchRecordings() }
        // why: another device may have moved the box while this one slept; a signed-out device asks nothing.
        Task { await runSync(.foreground) }
    }

    /// Re-posts the practice reminders from the box standing now.
    func replanReminders() {
        guard let box else { return }
        let targetName = LanguageNames.display(box.joinStamp.target, catalog: catalog)
        Task { await store.replanReminders(state: box, targetName: targetName) }
    }

    // MARK: - Persistence & stats

    /// Recompute everything derived from the box: the statistics, the growth
    /// ladder, the Home standing, the trees and the activity strip.
    ///
    /// The ONE place any of them go stale, and so the one place they are taken
    /// again — every path that can move the box ends here (a mutation, a
    /// language switch, a booked day, a foreground). Screens read the results
    /// as values; nothing on a hot path derives them for itself.
    func refreshStats() {
        // why: the grader snapshots the join, and this runs wherever the join,
        // the queue or the profile's languages can have moved — so this is the
        // one place it goes stale.
        cachedProduceGrader = nil
        let now = Date().epochMillis
        let tz = currentTzId()
        stats = box.map {
            BoxEngine.shared.statistics(state: $0, nowEpochMillis: now, tzId: tz,
                                         otherLanguagesAnswerDays: otherLanguagesAnswerDays)
        }
        growth = box.map {
            BoxEngine.shared.growth(state: $0, nowEpochMillis: now, tzId: tz)
        } ?? []
        home = box.map {
            HomeStanding.companion.of(state: $0, nowEpochMillis: now, tzId: tz,
                                      otherLanguagesAnswerDays: otherLanguagesAnswerDays)
        }
        trees = composedAreaGrowth()
        #if DEBUG
        // UI-test hook: `-uitest-trees 0.55` stands a fabricated box of that age
        // on Home and on a round's summary (`SampleTrees`).
        if let age = uitestTreesAge { trees = SampleTrees.shared.trees(age: age) }
        #endif
        activity = composedActivityWindow(now: now, tzId: tz)
        areaGroupSections = composedAreaGroupSections()
        shelves = box.map { BoxBrowser.shared.shelfCounts(state: $0) } ?? [:]
        areaStatsByName = Dictionary(uniqueKeysWithValues: (stats?.areas ?? []).map { ($0.name, $0) })
        cardTotal = box?.cards.count ?? 0
        cardsByArea = box.map { BoxBrowser.shared.cardsByArea(state: $0) } ?? [:]
        boxDrills = BoxDrills(model: self)
    }

    /// What the trainer card can offer for this pair. A catalog question, not a
    /// box one, so it is asked when the profile changes rather than with the rest.
    func refreshTrainerContent() {
        pairContent = PairContent.resolve(catalog: catalog, source: sourceLanguage,
                                          target: targetLanguage,
                                          areaNaming: composedAreaNaming(catalog:))
    }

    /// Re-asks `anyWordAudible`, wherever the join or the device's voices can have moved.
    func refreshAudibility() {
        anyWordAudible = composedAnyWordAudible()
    }

    /// Downloads the recording packs the pair lacks, the target's first, then those of `also` (a memory board's translation),
    /// and re-reads the catalog once one lands so its manifest counts.
    /// Recordings sit outside the fingerprint, so a running session keeps its cards.
    func fetchRecordings(also: [String] = []) async {
        guard !fetchingRecordings, let catalog, let target = targetLanguage else { return }
        let missing = ([target, sourceLanguage] + also).filter { !catalog.hasRecordings(lang: $0) }
        guard !missing.isEmpty else { return }
        fetchingRecordings = true
        defer { fetchingRecordings = false }
        guard await RecordingPacks.fetch(missing),
              let reloaded = await BundleCatalogSource.load() else { return }
        self.catalog = reloaded
        refreshTrainerContent()
        refreshAudibility()
    }

    /// Reload `otherLanguagesAnswerDays` for every catalog language except
    /// `target`. A sibling box that is missing or fails to decode is simply
    /// skipped — its own load path surfaces the real error when the learner
    /// switches to it; the streak merge only wants what is readable.
    private func reloadOtherLanguagesAnswerDays(excluding target: String) async {
        otherLanguagesAnswerDays = await store.answerDays(excluding: target, tzId: currentTzId())
    }

}
