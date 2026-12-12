package net.spross.app

/**
 * The English chrome table.
 *
 * Also the one every source without chrome of its own falls back to ([Chrome.forSource]).
 *
 * GENERATED from App/Sources/Resources/Localizable.xcstrings by scripts/chrome.py —
 * do not edit. Change the wording in the String Catalog, run `scripts/chrome.py --fix`,
 * and both phones say the same sentence by construction.
 */
internal object ChromeEn : Chrome {
    override val greetMorning = listOf(
        "Some %s to wake up to?",
        "A spoonful of %s with breakfast?",
        "%s for the early bird?",
    )
    override val greetDay = listOf(
        "A breather with %s?",
        "A quick bite of %s?",
    )
    override val greetEvening = listOf(
        "Clocking out with %s?",
        "%s at sunset?",
    )
    override val greetNight = listOf(
        "%s under the stars?",
        "A little %s before lights out?",
        "%s for the night owl?",
    )
    override val homeName = "Home"
    override val homeGreetingMorningAddressee = "early bird"
    override val homeGreetingNightAddressee = "night owl"
    override val homeDoneExtraRound = "One more round?"
    override val homeDoneTitle = "Good for today"
    override val boxCardDue = "due"
    override val onboardingWelcome = "Welcome to Spross!"
    override val onboardingImport = "Import backup"
    override val onboardingKnownQuestion = "Which language do you speak?"
    override val onboardingLearningQuestion = "Which language are you learning?"
    override val settingsKnownTitle = "I Speak"
    override val settingsLearningTitle = "I'm Learning"
    override val onboardingNameQuestion = "How should Spross greet you?"
    override val onboardingStart = "Let's go!"
    override val onboardingTourTitle = "How Spross Works"
    override val onboardingTourHome = "Tap the card at the top for today's round. Everything below it is extra practice."
    override val onboardingTourBox = "Choose what you learn: tap the arrow beside an area, like food or animals, and its words come next. Pick nothing and Spross starts with everyday words."
    override val onboardingTourMeadow = "Practice one thing deeply: numbers, letters, dates or whole sentences. Pick whatever still feels shaky."
    override val onboardingTourRoundTitle = "Your First Round"
    override val onboardingTourRound = "You see a word and ask yourself: do you know it? Reveal it, say honestly how well you knew it, and write it once if you didn't. That decides when it comes back."
    override val onboardingTourAdaptive = "Everything starts easy, and Spross adds more as you get it right."
    override val commonCheck = "Check"
    override val commonReveal = "Reveal"
    override val commonNext = "Next"
    override val sessionGrammarAlso = "also: %s"
    override val sessionMeansAlso = "also means: %s"
    override val sessionOtherWord = "By the way: %1\$s means “%2\$s”"
    override val sessionAnswerPlaceholder = "In %s …"
    override val sessionRatingQuestion = "How well did you know it?"
    override val sessionCoachRecognize = "Take a moment. Does it ring a bell?"
    override val sessionCoachGrade = "Answer honestly — it decides when you see it again."
    override val sessionCoachWrite = "Write it once, so it sinks in."
    override val sessionCoachRules = "Tap the plural to see the rule behind it."
    override val a11yRulesLink = "Opens the rule behind it"
    override val sessionRatingHard = "Shaky"
    override val sessionRatingGood = "Knew it"
    override val sessionRatingUnknown = "Not at all"
    override val sessionDoneTitle = "All done!"
    override val sessionDoneKeepPracticing = "Keep practicing"
    override val commonDone = "Done"
    override val sessionGrammarPluralEquals = "= pl."
    override val sessionGrammarPluralOnly = "pl. only"
    override val sessionGrammarPlural = "pl. %s"
    override val a11yGlyphFeminineForm = "Feminine form"
    override val a11yGlyphMasculineForm = "Masculine form"
    override val a11yGlyphNeuterForm = "Neuter form"
    override val formMarkerPl = "pl."
    override val formMarkerNom = "nom."
    override val formMarkerGen = "gen."
    override val formMarkerDat = "dat."
    override val formMarkerAcc = "acc."
    override val formMarkerIns = "instr."
    override val formMarkerLoc = "loc."
    override val formMarkerVoc = "voc."
    override val formMarkerClass = "cl. %s"
    override val a11yActionReadAloud = "Read words aloud"
    override val a11yStateOn = "on"
    override val a11yStateOff = "off"
    override val a11yActionPronounce = "Pronounce"
    override val settingsAbout = "About"
    override val settingsFeedback = "Send feedback"
    override val settingsUpdateButton = "Updates"
    override val settingsUpdateTitle = "Newer Versions"
    override val settingsUpdateOffer = "Obtainium tells you when a new version is out. Without it, you'll need to download updates yourself."
    override val settingsUpdateObtainium = "Get Obtainium"
    override val settingsUpdateDownload = "Download directly"
    override val settingsAudioTitle = "Read Words Aloud"
    override val settingsAudioOptionOff = "No autoplay"
    override val settingsAudioOptionRecordings = "Recordings"
    override val settingsAudioOptionTts = "Speech"
    override val settingsAudioHintOff = "Words play only when you tap them."
    override val settingsAudioHintRecordings = "Plays a recording if there is one, else the system voice."
    override val settingsAudioHintRecordingsOnly = "Words with a recording are read aloud automatically."
    override val settingsAudioHintTts = "The system voice reads every word with its article."
    override val settingsAudioVoiceDownload = "The %s voice isn't downloaded yet. Download it in speech settings."
    override val settingsAudioEngineInstall = "Install Google's speech services to also hear words without a recording."
    override val settingsRemindersTitle = "Reminders"
    override val settingsRemindersOptionOff = "Off"
    override val settingsRemindersOptionUsual = "Automatic"
    override val settingsRemindersOptionSet = "Set Times"
    override val settingsRemindersHintPaused = "Paused because you haven't practiced in a week. They resume once you practice."
    override val settingsRemindersHintDenied = "Notifications for Spross are turned off in Settings."
    override val settingsRemindersAdd = "Add Time"
    override val settingsRemindersRemove = "Remove %s"
    override val reminderChannel = "Practice Reminders"
    override val reminderTitle = "Time for your words"
    override val reminderBodyDue = "%d words are ready for review."
    override val reminderBodyDueOne = "%d word is ready for review."
    override val reminderBodyFresh = "A few minutes with your words?"
    override val reminderTitleLastCall = listOf(
        "Last chance for your streak!",
        "Your flame is flickering!",
        "One round keeps the fire alive!",
    )
    override val creditsTitle = "Legal & Licenses"
    override val creditsRecordings = "%d recordings"
    override val creditsRecordingsOne = "%d recording"
    override val creditsFont = "Typeface: Nunito — SIL Open Font License 1.1"
    override val creditsUnmodified = "Recordings shipped unmodified"
    override val creditsCommonsNote = "Recordings from Wikimedia Commons"
    override val creditsOpenFile = "Open on Wikimedia Commons"
    override val legalTitle = "Legal Notice"
    override val legalCompany = "Polygon GmbH"
    override val legalAddressValue = "Bamberger Str. 43\n96215 Lichtenfels, Germany"
    override val legalDirectorLabel = "Represented by"
    override val legalDirectorValue = "Janek Janetzko"
    override val legalRegisterLabel = "Register"
    override val legalRegisterValue = "Amtsgericht Coburg, HRB 7580"
    override val legalVatLabel = "VAT ID"
    override val legalVatValue = "DE457826625"
    override val legalContactLabel = "Contact"
    override val legalPrivacy = "Privacy Policy"
    override val trainerHubTitle = "Meadow"
    override val trainerHubSubtitle = "Quick games for spare moments"
    override val trainerDrillLetters = "Letters"
    override val lettersAskHear = "Which letter is this?"
    override val lettersAskSpell = "What's missing in the word?"
    override val lettersAskDictation = "Write what you hear"
    override val a11yGlyphLetter = "Letter %s"
    override val a11yActionReplayPrompt = "Play it again"
    override val trainerSprosse = "Sprosse %s"
    override val trainerLadderTap = "Tap a Sprosse to start there."
    override val trainerLadderBest = "Best yet: %s in a row · %s answers in one run"
    override val a11yTrainerSprosseLocked = "locked"
    override val a11yTrainerUnlocked = "Unlocked: %s"
    override val trainerRunStreak = "🔥 %s in a row"
    override val trainerRunScoreOne = "⭐ %d point"
    override val trainerRunScore = "⭐ %d points"
    override val sessionAlmostTypo = "Almost! Correct spelling"
    override val sessionAlmostMerged = "Right — it also means"
    override val sessionAlmostFamily = "Almost! The word asked for"
    override val trainerResultTasksDoneOne = "%d task"
    override val trainerResultTasksDone = "%d tasks"
    override val trainerResultBestStreak = "🔥 %s in a row"
    override val trainerPauseTitleCount = "A good stretch"
    override val trainerPauseTitleImproved = "A step further"
    override val trainerPauseTitleStruggling = "Tough going"
    override val trainerPauseStrugglingHint = "A lot is slipping right now — stopping here is fine; it sits better with a fresh head."
    override val a11yVerdictCorrect = "Correct"
    override val a11yVerdictAlmost = "Almost correct"
    override val a11yVerdictWrong = "Wrong"
    override val a11yVerdictNotAnswered = "Not answered"
    override val commonClose = "Close"
    override val trainerDrillNumbers = "Numbers"
    override val numbersTitle = "Numbers · %s"
    override val lettersTitle = "Letters · %s"
    override val rulesTitle = "%s at a Glance"
    override val trainerOverviewPractice = "Practice"
    override val trainerOverviewStart = "Start"
    override val trainerReferenceTapToHear = "Every row speaks when tapped"
    override val boxTapToHear = "Words speak when tapped"
    override val numbersReference = "How this language counts"
    override val commonNotes = "What to watch out for"
    override val datesNewWord = "New: %s"
    override val numberSections = mapOf(
        "base" to "Zero to fifteen",
        "tens" to "The tens",
        "irregulars" to "Sixteen to thirty",
        "compounds" to "Put together",
        "hundreds" to "The hundreds",
        "places" to "Thousand, million, billion",
        "forms" to "Beyond counting",
    )
    override val trainerDrillNumbersExerciseClock = "Time"
    override val trainerDrillNumbersExercisePhrases = "Sentences"
    override val trainerDrillNumbersExerciseForms = "Forms"
    override val trainerModifierReverse = "Reversed"
    override val trainerModifierReverseHint = "The reading is shown, the digits are owed."
    override val trainerModifierFast = "Fast"
    override val trainerModifierFastHint = "One clean answer per Sprosse instead of %d."
    override val trainerModifierMix = "Mixed Up"
    override val trainerModifierMixHint = "The direction flips every task, and forms grow to the size the numbers reached."
    override val trainerChallengeTitle = "Challenge"
    override val trainerChallengeHint = "%d seconds on the same questions as someone else: start one and send its code, or enter a code you were sent."
    override val trainerChallengeStart = "New challenge"
    override val trainerChallengeCode = "Code you were sent"
    override val trainerChallengeAccept = "Accept"
    override val trainerChallengeUnreadable = "That code does not match. Check it — and both phones need the same app version."
    override val trainerChallengeOtherLanguage = "That challenge is for %s."
    override val trainerChallengePhrases = "A challenge asks numbers, the clock or forms — not sentences."
    override val trainerChallengeWon = "More than their %d!"
    override val trainerChallengeTied = "A tie: they had %d too."
    override val trainerChallengeLost = "They had %d."
    override val trainerChallengeSend = "Send: %s"
    override val trainerChallengeMessage = "My score in the Spross numbers drill: %d. Can you beat it? Play the same questions here: %s"
    override val numbersCombineLocked = "Several in one run, once everything is unlocked."
    override val numbersUnlock = "Unlocks at:"
    override val numbersBest = "Best yet:"
    override val numbersSprosseOne = "🔢 %d digit"
    override val numbersSprosse = "🔢 %d digits"
    override val numbersAnswerPlaceholder = "In digits …"
    override val numbersNewPlace = "New place: %s"
    override val numbersNewForm = "New: %s"
    override val numbersLookup = "Look up numbers"
    override val trainerResultNewRecord = "New record!"
    override val lettersStageChoiceEasy = "The letter you heard, among four"
    override val lettersStageChoiceConfusable = "The same choice, among lookalikes"
    override val lettersStageTyped = "Write the letter yourself"
    override val lettersStageDictation = "Whole words from your vocabulary, by ear"
    override val lettersStageDictationLocked = "Needs more words you know that this device can read out"
    override val lettersUnavailable = "This device cannot say a letter yet — that needs a voice for the language."
    override val lettersAlphabetTitle = "Alphabet"
    override val a11yLettersAlphabetSpeakName = "Hear the name"
    override val a11yLettersAlphabetSpeakExample = "Hear the example"
    override val trainerDrillCountries = "Countries"
    override val countriesTitle = "Countries · %s"
    override val countriesReference = "The Atlas"
    override val countriesReverseHint = "Asks in %s, you answer in %s."
    override val countrySprossen = listOf(
        "The countries of your languages",
        "Plus: what is the language itself called?",
        "Plus: what are the people from there called?",
        "More countries: the app's languages",
        "Plus: which language is spoken there?",
        "More countries: common languages of the world",
        "Plus: which country is this, from its flag alone?",
        "More countries: the rest of the atlas",
        "Plus: where is this language spoken?",
    )
    override val countriesSprosseRepeats = "The same questions, more practice"
    override val countryTiers = listOf(
        "Your languages",
        "The app's languages",
        "Common languages",
        "Less common languages",
    )
    override val countriesAskCountry = "What is this country called?"
    override val countriesAskFlag = "Which country is this?"
    override val countriesAskLanguage = "What is this language called?"
    override val countriesAskNationality = "What are these people called?"
    override val countriesAskSpokenIn = "Which language is spoken there?"
    override val countriesAskSpokenWhere = "Where is this language spoken?"
    override val trainerDrillDates = "Dates"
    override val datesTitle = "Dates · %s"
    override val datesReference = "The Calendar"
    override val datesReverseHint = "Asks in %1\$s, you answer in %2\$s."
    override val datesReverseHintBack = "Asks in %1\$s — the names answered in %2\$s, the dates written in digits."
    override val dateSprossen = listOf(
        "The names, tapped",
        "The weekdays",
        "The months",
        "Day and month",
        "The whole date",
        "The date with its year",
    )
    override val datesAskName = "Which of these is it?"
    override val datesAskWeekday = "What is this weekday called?"
    override val datesAskMonth = "What is this month called?"
    override val datesAskDate = "How is this date read?"
    override val trainerDrillWordScramble = "Word Scramble"
    override val trainerDrillOpposites = "Opposites"
    override val trainerDrillSentenceScramble = "Sentence Scramble"
    override val scrambleSentenceHint = "Tap the words into order"
    override val a11yScrambleArrangement = "Your order"
    override val a11yScrambleBank = "Words to choose from"
    override val a11yActionTakeBack = "Take back"
    override val boxTitle = "Your Orchard"
    override val boxName = "Orchard"
    override val boxSubtitle = "%1\$s of %2\$s cards being tended"
    override val boxOwnShelf = "Your own words"
    override val boxOwnWordExplainer = "Your own words are yours alone. A growing catalog never touches them."
    override val boxOwnWordComment = "Note (optional)"
    override val boxOwnWordExplainerRemark = "A note only: it goes to the catalog and is never asked."
    override val a11yBoxShelfQueue = "Sow the words from %s"
    override val boxCardShowInBox = "Show in the catalog"
    override val boxCardQueue = "Sow this word"
    override val boxCardUnqueue = "Unsow this word"
    override val a11yBoxShelfUnqueue = "Unsow the words from %s"
    override val boxCardQueued = "Sown"
    override val a11yBoxCardSuspended = "Paused"
    override val boxCardUnsuspend = "Wake"
    override val boxCardSuspend = "Stop asking this"
    override val boxCardLasts = "Lasts %d days"
    override val boxCardLastsOne = "Lasts %d day"
    override val boxCardActions = "What you can do with this word"
    override val boxCardForget = "Reset progress"
    override val boxCardOwnFrom = "Make your own word"
    override val a11yReportReported = "Reported"
    override val progressAllSettledCount = "%d settled"
    override val progressAllSettledCountOne = "%d settled"
    override val progressAllGrowingCount = "%d growing"
    override val progressAllGrowingCountOne = "%d growing"
    override val boxAreaPhrasesLockedShort = "%d sentences"
    override val boxAreaPhrasesLockedShortOne = "%d sentence"
    override val a11yStateExpanded = "expanded"
    override val a11yStateCollapsed = "collapsed"
    override val boxStageFresh = "Fresh"
    override val boxStageLapsed = "Shaky"
    override val boxStageGrowing = "Growing"
    override val a11yBoxStageSettled = "Settled"
    override val boxSearchButton = "Search"
    override val boxSearchPlaceholder = "Word or area"
    override val boxSearchHint = "Words in either language, and the names of the areas."
    override val boxSearchAreas = "Areas"
    override val boxSearchWords = "Words"
    override val boxSearchNothing = "Nothing for “%s” in the catalog."
    override val boxSearchWriteOwn = "Write “%s” yourself"
    override val a11yBoxSearchClear = "Clear search"
    override val boxOwnWordTitle = "Your Own Word"
    override val boxOwnWordInLanguage = "In %s"
    override val boxOwnWordPicture = "Picture (optional)"
    override val boxOwnWordAdd = "Add"
    override val boxOwnWordRemove = "Delete word"
    override val boxOwnWordEdit = "Edit word"
    override val boxOwnEntryEdit = "Edit entry"
    override val boxOwnWordSave = "Save"
    override val boxOwnWordSwap = "Swap direction"
    override val boxOwnWordExplainerSuggestion = "One side only: the word is kept as a suggestion and not asked yet."
    override val reportAction = "Report a problem"
    override val reportEdit = "Edit report"
    override val reportDismiss = "Withdraw report"
    override val reportTitle = "Report a Problem"
    override val reportSend = "Report"
    override val reportComment = "What's wrong? (optional)"
    override val reportTyped = "You typed:"
    override val reportExplainer = "Goes to whoever maintains the catalog. It changes nothing about the word’s schedule."
    override val boxOwnTitle = "Your Own Content"
    override val boxOwnSuggestions = "Suggestions"
    override val boxOwnNotes = "Notes"
    override val boxOwnReported = "Reported"
    override val a11yBoxOwnWordAddAction = "Add a word"
    override val boxOwnWordNeedsTranslation = "Needs translation"
    override val boxOwnMatchTitle = "Merge"
    override val boxOwnMatchAction = "Compare words & suggestions"
    override val boxOwnMatchNone = "The catalog has none of your words yet."
    override val boxOwnMatchGroupWhole = "Both halves agree"
    override val boxOwnMatchGroupHalf = "One half agrees"
    override val boxOwnMatchMerge = "Merge %d"
    override val reportExportSend = "Send"
    override val reportExportScopeNew = "Only what is new"
    override val reportExportScopeOutbox = "Only suggestions and reports"
    override val reportExportScopeAll = "Everything"
    override val reportExportScopeAllClear = "Everything, then clear"
    override val reportExportClearConfirm = "Delete %d suggestions and reports? Your own word pairs stay."
    override val briefingTitle = "Conversation"
    override val briefingRowSubtitle = "Practice your words in an AI chat"
    override val briefingLead = "Practice your words in a chat you already use. Spross writes the prompt for you."
    override val briefingStepCopy = "Copy the text and paste it into any AI chat."
    override val briefingStepTalk = "Talk about whatever you like — it keeps to the words you have and adds a few of its own."
    override val briefingStepBack = "When you are done, ask for the new words and paste that list back here."
    override val briefingCopied = "Copied"
    override val briefingShare = "Share"
    override val briefingReturnTitle = "Bring in the Harvest"
    override val briefingReturnLead = "Paste the word list your chat sent back. New words are already picked — review them and keep the ones you want."
    override val briefingReturnPaste = "Paste"
    override val briefingReturnEmpty = "There is no word list in the clipboard."
    override val briefingReturnFile = "From a file"
    override val briefingReturnFileEmpty = "There is no word list in this file."
    override val briefingGroupNew = "Brand new"
    override val briefingGroupNear = "Close to words you have"
    override val briefingGroupHeld = "You already have"
    override val briefingReturnKeepOne = "Keep %d word"
    override val briefingReturnKeep = "Keep %d words"
    override val sessionDoneTalk = "Chat about them"
    override val settingsTitle = "Settings"
    override val settingsNameTitle = "Your Name"
    override val settingsNamePlaceholder = "Name or nickname"
    override val settingsProfileSwitching = "Switching…"
    override val settingsRestartTutorialButton = "Restart tutorial"
    override val settingsRestartTutorialHint = "Your progress isn't affected."
    override val settingsResetButton = "Reset %s …"
    override val settingsResetHint = "Deletes your progress in this language. Your own words and other languages are unaffected."
    override val settingsResetConfirm = "Delete all learning progress for %s and start over with the first words?"
    override val settingsBackupTitle = "Backup"
    override val settingsBackupExport = "Export"
    override val settingsBackupExportAll = "All languages"
    override val settingsBackupExportOnly = "%s only"
    override val settingsBackupImport = "Import"
    override val settingsBackupHint = "Save your progress to a file to restore it later or on a new phone. Import also reads word lists from Anki, Quizlet or a spreadsheet."
    override val settingsBackupConfirm = "Combine the progress for %s with the one in this backup?"
    override val settingsBackupCombine = "Combine"
    override val settingsBackupExportFailed = "The backup could not be saved."
    override val settingsBackupImportFailed = "This file is neither a Spross backup nor a word list, or cannot be read."
    override val settingsSyncTitle = "Sync"
    override val settingsSyncBeta = "Beta"
    override val settingsSyncHint = "Keep your progress the same on all your devices. Sign in with your email address, no password needed."
    override val settingsSyncEmail = "Email address"
    override val settingsSyncSendCode = "Send code"
    override val settingsSyncCodeSent = "A code was sent to %s."
    override val settingsSyncCode = "6-digit code"
    override val settingsSyncSignIn = "Sign in"
    override val settingsSyncResend = "Send a new code"
    override val settingsSyncOtherAddress = "Use another address"
    override val settingsSyncWithDevice = "Sign in with another device"
    override val settingsSyncWithDeviceHint = "On a device that is signed in, open Settings, Sync, Add a device. Then scan its QR code or type the code here."
    override val settingsSyncLinkCode = "Code from the other device"
    override val settingsSyncScan = "Scan QR code"
    override val settingsSyncSignedIn = "Signed in as %s"
    override val settingsSyncLastSynced = "Last synced %s"
    override val settingsSyncNotYet = "Not synced yet"
    override val settingsSyncSyncing = "Syncing…"
    override val settingsSyncNow = "Sync now"
    override val settingsSyncAddDevice = "Add a device"
    override val settingsSyncAddDeviceHint = "On the other device, open Settings, Sync, Sign in with another device, and scan this code. It works once, for a few minutes."
    override val settingsSyncSignOut = "Sign out"
    override val settingsSyncSignOutConfirm = "Sign out on this device? Your progress stays here."
    override val settingsSyncDelete = "Delete account …"
    override val settingsSyncDeleteConfirm = "Delete your sync account? The copy on the server is removed for all your devices; your progress on each device stays."
    override val settingsSyncDeleteButton = "Delete account"
    override val settingsSyncErrorOffline = "The server cannot be reached right now. Check the connection."
    override val settingsSyncErrorBusy = "Too many tries. Wait a few minutes."
    override val settingsSyncErrorServer = "Something went wrong on the server. Try again later."
    override val settingsSyncErrorWrongCode = "This code is wrong or has expired."
    override val settingsSyncErrorSignedOut = "You were signed out. Sign in again to keep syncing."
    override val settingsSyncErrorTooLarge = "Your progress has grown too large to sync."
    override val settingsSyncErrorNewerApp = "Another device uses a newer Spross. Update this one to keep syncing."
    override val settingsSyncErrorUnreadable = "The copy on the server cannot be read."
    override val settingsSyncErrorCamera = "The camera is not available. Type the code instead."
    override val a11ySyncQr = "QR code for signing in another device"
    override val importLarge = "This file has %s lines. Read them all?"
    override val importLargeRead = "Read all"
    override val importWordsTitle = "Words from the file"
    override val commonCancel = "Cancel"
    override val commonReset = "Reset"
    override val commonClear = "Clear"
    override val commonCopy = "Copy"
    override val sessionCopyPlaceholder = "Write it once in %s …"
    override val sessionCopyMismatch = "Not quite — the word is right above."
    override val sessionSkip = "Skip"
    override val sessionHearCantListen = "Can't listen right now?"
    override val commonVolumeLow = "Your volume is almost off — turn it up to hear the words."
    override val homeDoneCaughtUp = "Nothing's due right now"
    override val homeTallyReviews = "%d reviews"
    override val homeTallyReviewsOne = "%d review"
    override val homeTallyNewCards = "%d newbies"
    override val homeTallyNewCardsOne = "%d newbie"
    override val homeTallyNewWordsOnly = "%s new words"
    override val tallySettled = "%d settled"
    override val tallySettledOne = "%d settled"
    override val homeTallyAhead = "%d refreshers"
    override val homeTallyAheadOne = "%d refresher"
    override val homeDoneQueued = "Your sown words are in the next round."
    override val homeDoneTomorrowFresh = "Fresh cards tomorrow. See you then! 👋"
    override val homeDoneTomorrowDue = "Tomorrow you can review %d cards."
    override val homeDoneTomorrowDueOne = "Tomorrow you can review %d card."
    override val headlineReviews = listOf(
        "Dive back into your words!",
        "Freshen up your words!",
        "Time to harvest!",
        "See what stuck!",
    )
    override val headlineWarmUp = listOf(
        "Say hi to a few old friends!",
    )
    override val headlineNewSet = listOf(
        "Time for new words!",
        "Let's sow some new words!",
        "Plant a few new words!",
    )
    override val headlineStreak = listOf(
        "Keep the streak burning!",
        "Feed the flame today!",
        "Stoke the fire!",
    )
    override val homeTallySomeCards = "A few cards for you."
    override val homeOfferHeldBack = "%d more ready for you."
    override val homeOfferStart = "Let's go!"
    override val homeOfferShortRound = "Just a short one?"
    override val homeSuggestionTitle = "How about %s?"
    override val homeSuggestionListening = "How about some listening?"
    override val homeSuggestionConversation = "How about a chat?"
    override val homeSuggestionReasonNewScript = "A new script is best learned early on"
    override val homeSuggestionReasonEarlyNumbers = "Numbers come in handy from day one"
    override val homeSuggestionReasonWordsSettled = "Enough words have settled to puzzle with"
    override val homeSuggestionReasonNeverRun = "Not tried yet"
    override val homeSuggestionReasonNotLately = "It's been a while"
    override val homeSuggestionReasonVariety = "For a change of pace"
    override val homeSuggestionReasonListening = "Reinforces shaky words, hands-free"
    override val homeSuggestionReasonConversation = "Talk with the words you already know"
    override val homeSuggestionWordsInstead = "Practice words instead"
    override val listenTitle = "Hear Your Words"
    override val listenSubtitle = "Reinforces shaky words\nhands-free or at bedtime"
    override val listenPause = "Pause"
    override val listenResume = "Resume"
    override val listenSkip = "Next word"
    override val listenBack = "Back"
    override val listenTimer = "Timer"
    override val listenMinutesLeft = "%d min"
    override val listenReport = "Report"
    override val listenFlagAudio = "Flag pronunciation of “%s”"
    override val listenFlaggedAudio = "Pronunciation of “%s” flagged"
    override val errorTitle = "Oops"
    override val errorCatalogMissing = "The content could not be loaded. (catalog missing from the app bundle)"
    override val errorContentUnavailable = "The content could not be loaded. (%s)"
    override val sessionDoneTallyNew = "%s sown"
    override val sessionDoneTallyNewOnly = "%s new words"
    override val sessionDoneTallyReviewed = "%s reviewed"
    override val sessionDoneTallyReviewedOnly = "%s words reviewed"
    override val sessionDoneRestHint = "Not much is sticking today. A tired head holds on poorly; tomorrow will go easier."
    override val sessionDoneGrowthUnclaimed = "Good that you showed up"
    override val sessionDoneGrowthOpened = "Your first words in good soil"
    override val pauseSprosse = listOf(
        "You climbed up to Sprosse %s!",
        "Up and up — all the way to Sprosse %s!",
        "You reached Sprosse %s!",
    )
    override val growthBlooming = listOf(
        "Saying what you sowed",
        "You've brought this into bloom",
        "Your tending shows",
    )
    override val growthSown = listOf(
        "You've sown here",
        "You've got this sprouting",
        "You're planting, word by word",
    )
    override val growthGrown = listOf(
        "You've grown what you can say",
        "Your words root deeper now",
        "Words are settling in",
    )
    override val progressLast14Days = "Last 14 days"
    override val commonDayOne = "day"
    override val commonDayOther = "days"
    override val widgetAwaitingTitle = "Open Spross"
    override val widgetAwaitingBody = "for fresh words"
}
