package net.spross.app

import androidx.compose.runtime.Stable
import net.spross.kern.catalog.LanguageChoices
import java.text.NumberFormat
import java.util.Locale

/**
 * UI chrome strings, rendered in the KNOWN language when chrome exists
 * (de/en today), otherwise en — design.md "Profile & onboarding".
 *
 * The two tables live beside this file ([ChromeDe], [ChromeEn]) and are GENERATED from
 * the iOS String Catalog by `scripts/chrome.py` — the words themselves are never written
 * here. A new field is worded in `App/Sources/Resources/Localizable.xcstrings` and declared
 * below under the name its key camelCases to (`box.card.due` → `boxCardDue`), which is the
 * whole of the binding; a pre-commit check keeps the two in step, so the same surface
 * cannot read differently on the two phones.
 * Placeholders are java-format, rendered with `.format(...)`.
 *
 * What a string MEANS is its catalog entry's `comment`, where the other phone and whoever
 * translates it read the same sentence. What a field says here is what only Kotlin can:
 * the shape a list or map takes, the kern enum it is indexed by, and the placeholders owed.
 *
 * An INTERFACE, and it cannot go back to being a class: a constructor holds one parameter per
 * string, and the JVM caps a method descriptor at 255 slots including `this` — a `data class`
 * spends eight more on `copy$default`'s bitmasks — so past ~250 strings the table died at class
 * LOAD with a `ClassFormatError` that named no field and took every chrome test with it.
 * Two generated objects implement this instead, which removes the ceiling rather than raising
 * it and turns a string one table is short of into a named "does not implement abstract member"
 * at the table that is short of it. `ChromeTableShapeTest` holds the rule.
 *
 * `@Stable` is load-bearing, not decoration: an interface has no fields for the compiler to
 * infer stability from, so without it a `chrome: Chrome` parameter reads as unstable. With it,
 * Compose compares the two singletons by `==` — identity here, which is exactly right.
 */
@Stable
interface Chrome {
    /**
     * The line over the day's card, naming the language the profile is learning (%s), in
     * the words that fit the hour: one list per [net.spross.kern.box.DayPart], indexed by
     * [net.spross.kern.box.partVariant]. Every line here NAMES the language and asks rather
     * than states — the register that SPEAKS it comes from the catalog instead, and the two
     * hours that lend an epithet carry a third line for it.
     */
    val greetMorning: List<String>
    val greetDay: List<String>
    val greetEvening: List<String>
    val greetNight: List<String>
    val homeName: String
    val homeGreetingMorningAddressee: String
    val homeGreetingNightAddressee: String
    val homeDoneExtraRound: String
    val homeDoneTitle: String
    val boxCardDue: String
    val onboardingWelcome: String
    val onboardingImport: String
    val onboardingKnownQuestion: String
    val onboardingLearningQuestion: String
    val settingsKnownTitle: String
    val settingsLearningTitle: String
    val onboardingNameQuestion: String
    val onboardingStart: String
    val tourWelcome: String
    val tourWhatsNew: String             // %s = app version
    val tourHighlightMeadow: String
    val tourHighlightMemory: String
    val tourHighlightListening: String
    val tourHighlightBox: String
    val tourFooter: String
    val settingsTour: String
    val commonCheck: String
    val commonReveal: String
    val commonNext: String
    val sessionGrammarAlso: String              // %s
    val sessionOtherWord: String     // %1$s %2$s
    val sessionAnswerPlaceholder: String // %s
    /** The lines the FIRST round teaches itself with, one per moment ([SessionCoach]). */
    val sessionCoachRecognize: String
    val sessionCoachProduce: String
    val sessionCoachWrite: String
    val sessionCoachRules: String
    val a11yRulesLink: String
    val sessionPairsCaption: String
    val sessionDoneTitle: String
    val sessionDoneKeepPracticing: String
    val commonDone: String
    val sessionGrammarPluralEquals: String
    val sessionGrammarPluralOnly: String
    val sessionGrammarPlural: String        // %s
    val sessionGrammarClass: String         // %s
    val a11yGlyphFeminineForm: String
    val a11yGlyphMasculineForm: String
    val a11yGlyphNeuterForm: String
    val formMarkerPl: String
    val formMarkerNom: String
    val formMarkerGen: String
    val formMarkerDat: String
    val formMarkerAcc: String
    val formMarkerIns: String
    val formMarkerLoc: String
    val formMarkerVoc: String
    val formMarkerClass: String                 // %s
    val a11yActionReadAloud: String
    val a11yStateOn: String
    val a11yStateOff: String
    val a11yActionPronounce: String
    val settingsAbout: String
    val settingsFeedback: String
    val settingsUpdateButton: String
    val settingsUpdateTitle: String
    val settingsUpdateOffer: String
    val settingsUpdateObtainium: String
    val settingsUpdateDownload: String
    val settingsAudioTitle: String
    val settingsAudioOptionOff: String
    val settingsAudioOptionRecordings: String
    val settingsAudioOptionTts: String
    val settingsAudioHintOff: String
    val settingsAudioHintRecordings: String
    val settingsAudioHintRecordingsOnly: String
    val settingsAudioHintTts: String
    val settingsAudioVoiceDownload: String // %s
    val settingsAudioEngineInstall: String
    val settingsRemindersTitle: String
    val homeReminderOfferTitle: String
    val homeReminderOfferBody: String
    val commonDismiss: String
    val settingsRemindersOptionOff: String
    val settingsRemindersOptionUsual: String
    val settingsRemindersOptionSet: String
    val settingsRemindersHintPaused: String
    val settingsRemindersHintDenied: String
    val settingsRemindersAdd: String
    val settingsRemindersRemove: String // %s
    val reminderChannel: String
    val reminderTitle: String
    val reminderBodyDue: String // %d
    val reminderBodyDueOne: String // %d
    val reminderBodyFresh: String
    /** The title on the day a miss would end the streak, one per variant kern picks from. */
    val reminderTitleLastCall: List<String>
    val creditsTitle: String
    val creditsRecordings: String // %d
    val creditsRecordingsOne: String // %d
    val creditsFont: String
    val creditsUnmodified: String
    val creditsCommonsNote: String
    val creditsOpenFile: String
    /** The address the notice answers on is kern's ([net.spross.kern.Legal]). */
    val legalTitle: String
    val legalCompany: String
    val legalAddressValue: String
    val legalDirectorLabel: String
    val legalDirectorValue: String
    val legalRegisterLabel: String
    val legalRegisterValue: String
    val legalVatLabel: String
    val legalVatValue: String
    val legalContactLabel: String
    val legalPrivacy: String
    val trainerHubTitle: String
    val trainerHubSubtitle: String
    val trainerDrillLetters: String
    val lettersAskHear: String
    val lettersAskSpell: String
    val lettersAskDictation: String
    val a11yGlyphLetter: String      // %s
    val a11yActionReplayPrompt: String
    val trainerSprosse: String             // %d
    val trainerLadderTap: String
    val trainerLadderBest: String          // %1$s %2$s
    val a11yTrainerSprosseLocked: String
    val a11yTrainerUnlocked: String  // %s
    val trainerRunStreak: String            // %d
    val trainerRunScoreOne: String
    val trainerRunScore: String            // %d
    // The captions an amber hold wears; the form itself follows, composed by
    // the reader, so the words stay one string and the layout stays each phone's.
    val sessionAlmostTypo: String
    val sessionAlmostFamily: String
    val trainerResultTasksDoneOne: String
    val trainerResultTasksDone: String         // %d
    val trainerResultBestStreak: String        // %d
    val trainerPauseTitleCount: String
    val trainerPauseTitleImproved: String
    val trainerPauseTitleStruggling: String
    val trainerPauseStrugglingHint: String
    val a11yVerdictCorrect: String
    val a11yVerdictAlmost: String
    val a11yVerdictWrong: String
    val a11yVerdictNotAnswered: String

    // ── The three overview pages ────────────────────────────────────────────────
    val commonClose: String
    val trainerDrillNumbers: String
    val numbersTitle: String       // %s
    val lettersTitle: String       // %s
    val rulesTitle: String         // %s
    val rulesSubtitle: String
    val rulesAll: String
    val trainerOverviewPractice: String
    val trainerOverviewStart: String
    val trainerReferenceTapToHear: String
    val boxTapToHear: String
    val numbersReference: String
    val commonNotes: String
    val datesNewWord: String                // %s
    /**
     * Kern's band key → the heading it takes. A map, because the bands are kern's to
     * grow: one it has no wording for still gets its rows rather than printing a key.
     */
    val numberSections: Map<String, String>
    val trainerDrillNumbersExerciseClock: String
    val trainerDrillNumbersExercisePhrases: String
    val trainerDrillNumbersExerciseForms: String
    val trainerModifierReverse: String
    val trainerModifierReverseHint: String
    val trainerModifierFast: String
    val trainerModifierFastHint: String   // %d
    val trainerModifierMix: String
    val trainerModifierMixHint: String
    val trainerChallengeTitle: String
    val trainerChallengeHint: String      // %d
    val trainerChallengeStart: String
    val trainerChallengeCode: String
    val trainerChallengeAccept: String
    val trainerChallengeUnreadable: String
    val trainerChallengeOtherLanguage: String  // %s
    val trainerChallengePhrases: String
    val trainerChallengeWon: String       // %d
    val trainerChallengeTied: String      // %d
    val trainerChallengeLost: String      // %d
    val trainerChallengeSend: String      // %s
    val trainerChallengeMessage: String   // %d %s
    val numbersCombineLocked: String
    val numbersUnlock: String
    val numbersBest: String

    // ── Inside a run ────────────────────────────────────────────────────────────
    val numbersSprosseOne: String
    val numbersSprosse: String            // %d
    val numbersAnswerPlaceholder: String
    val numbersNewPlace: String          // %s
    val numbersNewForm: String           // %s
    val numbersLookup: String
    val trainerResultNewRecord: String

    // ── The letter drill's stages, as the overview lists them ───────────────────
    val lettersStageChoiceEasy: String
    val lettersStageChoiceConfusable: String
    val lettersStageTyped: String
    val lettersStageDictation: String
    val lettersStageDictationLocked: String
    val lettersUnavailable: String
    val lettersAlphabetTitle: String
    val a11yLettersAlphabetSpeakName: String
    val a11yLettersAlphabetSpeakExample: String

    // ── The atlas: the Countries page and its run ───────────────────────────────
    val trainerDrillCountries: String
    val countriesTitle: String     // %s
    val countriesReference: String
    val countriesReverseHint: String // %1$s %2$s
    /**
     * The Sprossen, in the order they are climbed — one entry per Sprosse of kern's own ladder
     * ([net.spross.kern.trainer.CountryDrill.MAX_SPROSSE]), read through [countrySprosse].
     */
    val countrySprossen: List<String>
    /** The row an atlas Sprosse that adds nothing wears — the flag row of a reversed run. */
    val countriesSprosseRepeats: String
    /** How far from home a reference group sits, innermost first — read through [countryTier]. */
    val countryTiers: List<String>
    val countriesAskCountry: String
    val countriesAskFlag: String
    val countriesAskLanguage: String
    val countriesAskNationality: String
    val countriesAskSpokenIn: String
    val countriesAskSpokenWhere: String

    // ── The calendar: the Dates page and its run ────────────────────────────────
    val trainerDrillDates: String
    val datesTitle: String     // %s
    val datesReference: String
    val datesReverseHint: String // %1$s %2$s
    val datesReverseHintBack: String // %1$s %2$s
    /**
     * The Sprosse wordings by the KIND each Sprosse INTRODUCES, in full-ladder order — read through
     * [dateSprosse]. Unlike the atlas ladder the height here is the pair's own
     * ([net.spross.kern.trainer.DateDrill.maxSprosse]), so the on-screen number is the
     * row's position and never this index.
     */
    val dateSprossen: List<String>
    val datesAskName: String
    val datesAskWeekday: String
    val datesAskMonth: String
    val datesAskDate: String

    // ── The two scrambles: the chips, and the tile bank one of them is arranged on ──
    val trainerDrillWordScramble: String
    val trainerDrillOpposites: String
    val trainerDrillSentenceScramble: String
    /** The empty answer row wears it — the whole instruction a tile bank needs. */
    val scrambleSentenceHint: String
    /** What the answer row and the bank are CALLED; the row's value is kern's `arranged`. */
    val a11yScrambleArrangement: String
    val a11yScrambleBank: String
    val a11yActionTakeBack: String

    // ── Box browse ──────────────────────────────────────────────────────────────
    val boxTitle: String
    val boxName: String
    val boxSubtitle: String       // %1$d %2$d
    val boxOwnShelf: String
    val boxOwnWordExplainer: String
    /** The optional note beside a written word — and, written alone, the whole entry. */
    val boxOwnWordComment: String
    /** What the form says while the note is all there is: nothing is being learned. */
    val boxOwnWordExplainerRemark: String
    val a11yBoxShelfQueue: String          // %s = the area's name
    /** The jump from a search hit to the shelf the word lives on. */
    val boxCardShowInBox: String
    val boxCardQueue: String
    val boxCardUnqueue: String
    val a11yBoxShelfUnqueue: String        // %s = the area's name
    val boxCardQueued: String
    val a11yBoxCardSuspended: String
    val boxCardUnsuspend: String
    val boxCardSuspend: String
    /** Whole days of the card's stability, on the long press. */
    val boxCardLasts: String          // %d
    val boxCardLastsOne: String       // %d
    /**
     * Dropping ONE word's progress: it goes back to new and may be offered again.
     * The card stays, and so does anything filed against it — forgetting the answers
     * does not make the translation right.
     */
    val boxCardActions: String
    val boxCardForget: String
    val boxCardOwnFrom: String
    val a11yReportReported: String
    val progressAllSettledCount: String // %d
    val progressAllSettledCountOne: String
    val progressAllGrowingCount: String  // %d
    val progressAllGrowingCountOne: String
    val boxAreaPhrasesLockedShort: String // %d
    val boxAreaPhrasesLockedShortOne: String // %d
    val a11yStateExpanded: String
    val a11yStateCollapsed: String
    // A new card has no badge; past that a row reads fresh, lapsed, growing,
    // or settled (a seal with [a11yBoxStageSettled] as its spoken label).
    val boxStageFresh: String
    val boxStageLapsed: String
    val boxStageGrowing: String
    val a11yBoxStageSettled: String

    // ── Box search ──────────────────────────────────────────────────────────────
    val boxSearchButton: String
    val boxSearchPlaceholder: String
    val boxSearchHint: String
    val boxSearchAreas: String
    val boxSearchWords: String
    val boxSearchNothing: String     // %s
    val boxSearchWriteOwn: String    // %s
    val a11yBoxSearchClear: String
    val boxRecentHeading: String
    val boxRecentMore: String
    val boxRecentNext: String        // %s

    // ── Own-word form ───────────────────────────────────────────────────────────
    val boxOwnWordTitle: String
    val boxOwnWordInLanguage: String // %s
    val boxOwnWordPicture: String
    val boxOwnWordAdd: String
    val boxOwnWordRemove: String
    val boxOwnWordEdit: String
    /** Rewriting a SUGGESTION or a note — half a word, or no word at all, never a pair. */
    val boxOwnEntryEdit: String
    val boxOwnWordSave: String
    val boxOwnWordSwap: String
    val boxOwnWordExplainerSuggestion: String

    // ── Reporting a problem ─────────────────────────────────────────────────────
    val reportAction: String
    val reportEdit: String
    val reportDismiss: String
    val reportTitle: String
    val reportSend: String
    val reportComment: String
    val reportTyped: String
    val reportExplainer: String

    // ── Own content ─────────────────────────────────────────────────────────────
    val boxOwnTitle: String
    val boxOwnSuggestions: String
    /** The block of bare notes — what the learner said that names no word at all. */
    val boxOwnNotes: String
    val boxOwnReported: String
    val a11yBoxOwnWordAddAction: String

    // ── Feedback to the catalog ─────────────────────────────────────────────────
    val boxOwnWordNeedsTranslation: String


    // ── The catalog catching up with the learner's own words ────────────────────
    val boxOwnMatchTitle: String

    /** The action that opens it, beside the clear; it names WHAT it compares. */
    val boxOwnMatchAction: String
    val boxOwnMatchNone: String
    val boxOwnMatchGroupWhole: String
    val boxOwnMatchGroupHalf: String

    /** Moves the ticked words onto their catalog cards; `%d` is how many are ticked. */
    val boxOwnMatchMerge: String
    val reportExportSend: String
    val reportExportScopeNew: String
    val reportExportScopeOutbox: String
    val reportExportScopeAll: String
    val reportExportScopeAllClear: String
    val reportExportClearConfirm: String   // %d

    // ── The conversation the app does not host ──────────────────────────────────
    // The brief itself is kern's and is written in English (`Briefing`); everything
    // here is the chrome around handing it over and reading the answer back.
    val briefingTitle: String
    val briefingRowSubtitle: String
    val briefingLead: String
    val briefingStepCopy: String
    val briefingStepTalk: String
    val briefingStepBack: String
    val briefingCopied: String
    val briefingShare: String
    val briefingReturnTitle: String
    val briefingReturnLead: String
    val briefingReturnPaste: String
    val briefingReturnEmpty: String
    val briefingReturnFile: String
    val briefingReturnFileEmpty: String
    val briefingGroupNew: String
    val briefingGroupNear: String
    val briefingGroupHeld: String
    val briefingReturnKeepOne: String      // %d
    val briefingReturnKeep: String         // %d
    val sessionDoneTalk: String

    // ── Box settings ────────────────────────────────────────────────────────────
    val settingsTitle: String
    val settingsNameTitle: String
    val settingsNamePlaceholder: String
    val settingsProfileSwitching: String
    val settingsResetButton: String       // %s
    val settingsResetHint: String
    val settingsResetConfirm: String      // %s
    val settingsBackupTitle: String
    val settingsBackupExport: String
    val settingsBackupExportAll: String
    val settingsBackupExportOnly: String   // %s
    val settingsBackupImport: String
    val settingsBackupHint: String
    val settingsBackupConfirm: String     // %s
    val settingsBackupCombine: String
    val settingsBackupExportFailed: String
    val settingsBackupImportFailed: String
    val settingsSyncTitle: String
    val settingsSyncBeta: String
    val settingsSyncHint: String
    val settingsSyncEmail: String
    val settingsSyncSendCode: String
    val settingsSyncCodeSent: String      // %s
    val settingsSyncCode: String
    val settingsSyncSignIn: String
    val settingsSyncResend: String
    val settingsSyncOtherAddress: String
    val settingsSyncWithDevice: String
    val settingsSyncWithDeviceHint: String
    val settingsSyncLinkCode: String
    val settingsSyncScan: String
    val settingsSyncSignedIn: String      // %s
    val settingsSyncLastSynced: String    // %s
    val settingsSyncNotYet: String
    val settingsSyncSyncing: String
    val settingsSyncNow: String
    val settingsSyncAddDevice: String
    val settingsSyncAddDeviceHint: String
    val settingsSyncSignOut: String
    val settingsSyncSignOutConfirm: String
    val settingsSyncDelete: String
    val settingsSyncDeleteConfirm: String
    val settingsSyncDeleteButton: String
    val settingsSyncErrorOffline: String
    val settingsSyncErrorBusy: String
    val settingsSyncErrorServer: String
    val settingsSyncErrorWrongCode: String
    val settingsSyncErrorSignedOut: String
    val settingsSyncErrorTooLarge: String
    val settingsSyncErrorNewerApp: String
    val settingsSyncErrorUnreadable: String
    val settingsSyncErrorCamera: String
    val a11ySyncQr: String
    val importLarge: String               // %s
    val importLargeRead: String
    val importWordsTitle: String
    val commonCancel: String
    val commonReset: String
    val commonClear: String
    val commonCopy: String

    // ── Session turn ────────────────────────────────────────────────────────────
    val sessionCopyPlaceholder: String        // %s
    val sessionCopyMismatch: String
    val sessionRetypeLanguage: String         // %s
    val sessionSkip: String
    val sessionHearCantListen: String
    val commonVolumeLow: String

    // ── The day's standing (Home) ──────────────────────────────────────────────
    val homeDoneCaughtUp: String
    val homeTallyReviews: String        // %d
    val homeTallyReviewsOne: String
    val homeTallyNewCards: String       // %d
    val homeTallyNewCardsOne: String
    val homeTallyNewWordsOnly: String    // %d
    val tallySettled: String       // %d — a finished round's tally
    val tallySettledOne: String
    /** Which of the two a round names is [net.spross.kern.session.SessionOffer.summaryParts]'. */
    val homeTallyAhead: String          // %d
    val homeTallyAheadOne: String
    val homeDoneQueued: String
    val homeDoneTomorrowFresh: String
    val homeDoneTomorrowDue: String       // %d
    val homeDoneTomorrowDueOne: String    // %d

    // ── The session offer (Home's one card) ────────────────────────────────────
    /**
     * The phrasings each offer kind carries, indexed by
     * [net.spross.kern.session.SessionHeadline.variant] — kern picks which, from the
     * round's shape, so the same round headlines the same on both platforms.
     * How many each list holds is kern's, sized per kind by how often a learner meets it —
     * see [net.spross.kern.session.HeadlineKind]; the tables are generated to match.
     */
    val headlineReviews: List<String>
    val headlineWarmUp: List<String>
    val headlineNewSet: List<String>
    /** What the card says instead once a standing run is still owed today's work. */
    val headlineStreak: List<String>
    val homeTallySomeCards: String
    val homeOfferHeldBack: String   // %d
    val homeOfferStart: String
    val homeOfferShortRound: String

    // ── The suggested drill (Home's one card naming a drill, and why) ─────────
    val homeSuggestionTitle: String   // %s = the drill's hub name
    val homeSuggestionListening: String
    val homeSuggestionConversation: String
    val homeSuggestionReasonNewScript: String
    val homeSuggestionReasonEarlyNumbers: String
    val homeSuggestionReasonWordsSettled: String
    val homeSuggestionReasonNeverRun: String
    val homeSuggestionReasonNotLately: String
    val homeSuggestionReasonVariety: String
    val homeSuggestionReasonListening: String
    val homeSuggestionReasonConversation: String
    val homeSuggestionWordsInstead: String

    // ── Listening (Home's one row, and the run it opens) ───────────────────────
    val listenTitle: String
    val listenSubtitle: String
    val listenPause: String
    val listenResume: String
    val listenSkip: String
    val listenBack: String
    val listenTimer: String
    val listenMinutesLeft: String   // %d
    val listenReport: String
    val listenFlagAudio: String     // %s
    val listenFlaggedAudio: String  // %s

    // ── Load failures ───────────────────────────────────────────────────────────
    val errorTitle: String
    val errorCatalogMissing: String
    val errorContentUnavailable: String // %s

    // ── Round completion ────────────────────────────────────────────────────────
    val sessionDoneTallyNew: String          // %d
    val sessionDoneTallyNewOnly: String      // %d
    val sessionDoneTallyReviewed: String     // %d
    val sessionDoneTallyReviewedOnly: String // %d
    val sessionDoneRestHint: String

    val sessionDoneGrowthUnclaimed: String
    val sessionDoneGrowthOpened: String
    val pauseSprosse: List<String>             // %s each
    val growthBlooming: List<String>
    val growthSown: List<String>
    val growthGrown: List<String>

    // ── Activity strip ──────────────────────────────────────────────────────────
    val progressLast14Days: String
    val commonDayOne: String
    val commonDayOther: String

    // ── Memory game ─────────────────────────────────────────────────────────────
    val memoryTitle: String
    val memorySubtitle: String
    val memorySetupPlayers: String
    val memorySetupFaces: String
    val memorySetupSize: String
    val memoryFacesWords: String
    val memoryFacesWordsWithPictures: String
    val memoryFacesPictures: String
    val memoryPlayerDefault: String      // %d
    val memorySetupLanguage: String
    val memorySetupTranslation: String
    val memoryPlayersOpen: String
    val memorySetupDeck: String
    val memoryDeckMet: String
    val memoryDeckShaky: String
    val memoryDeckEverything: String
    val memoryTopicPeoples: String
    val nextPairsOne: String             // %d
    val nextPairs: String                // %d
    val memorySetupPlay: String
    val memorySetupShort: String
    val memorySetupBest: String          // %s
    val memoryTurn: String               // %s
    val memoryTurnAgain: String          // %s
    val memoryResultCleared: String      // %s
    val memoryResultRecord: String
    val memoryResultWinner: String       // %s
    val memoryResultTie: String          // %s
    val memoryAgain: String
    val memoryResultChange: String
    val a11yMemoryCell: String           // %1$d %2$d
    val a11yMemoryDown: String
    val a11yMemoryFound: String          // %s
    val a11yMemoryFoundBy: String        // %1$s %2$s
    val memoryRun: String                // %d

    // ── Placement ───────────────────────────────────────────────────────────────
    val onboardingLevelQuestion: String  // %s = the language being learned
    val placementLevelStarting: String
    val placementLevelBasics: String
    val placementLevelGettingBy: String
    val placementLevelComfortable: String
    val placementCount: String           // %1$s %2$s, both [counted]
    val placementCountNone: String       // %s [counted]
    val placementCheckTitle: String
    val placementCheckSubtitle: String
    val placementCheckResult: String     // %1$s area %2$s [counted]
    val placementCheckResultCapped: String // %1$s area %2$s [counted]
    val placementCheckResultNone: String
    val placementShelfQuestion: String
    val placementShelfSubtitle: String
    val placementShelfPick: String
    val placementShelfInOrder: String
    val placementShelfInOrderSubtitle: String
    val placementSettingsTitle: String
    val placementSettingsValue: String   // %1$s level %2$s [counted]
    val placementSettingsUnset: String
    val placementAdjustHint: String
    val placementApply: String
    val placementStart: String

    // ── Home-screen widget ──────────────────────────────────────────────────────
    val widgetAwaitingTitle: String
    val widgetAwaitingBody: String
    companion object {
        /** Which language carries the chrome — and the en fallback — is kern's rule; only the table map is ours. */
        fun forSource(source: String): Chrome = forLanguage(LanguageChoices.chromeLanguage(source))

        /** The table for a chrome language kern already chose. */
        fun forLanguage(chromeLanguage: String): Chrome = if (chromeLanguage == "de") ChromeDe else ChromeEn
    }
}

/**
 * The declining count line: [one] at exactly 1, else [many] — and the count goes into
 * whichever was picked. Both forms carry the number, because both are one plural category
 * of the same counted key in the catalog ("%d Wiederholung" / "%d Wiederholungen").
 */
fun Chrome.countLine(one: String, many: String, count: Int): String =
    (if (count == 1) one else many).replace("%d", counted(count))

/** The chrome language's locale — [Chrome.forLanguage] read backward. */
val Chrome.locale: Locale get() = if (this === ChromeDe) Locale.GERMAN else Locale.ENGLISH

/**
 * [n] as chrome shows it, its digits grouped the chrome language's way ("1.305" in German) —
 * a bare `.format(n)` would not group, and `%,d` would follow the device region.
 */
fun Chrome.counted(n: Number): String = NumberFormat.getIntegerInstance(locale).format(n)

