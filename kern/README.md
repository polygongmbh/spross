# SprossKern -- engine contract
The engine's standing contract (scheduling, growth, sessions, grading, snapshots) and its product frame.
Neighbors: app-layer rules `../docs/design.md`, each element's page under `../docs/`.

Product frame:
any source (known) / target (learning) language pair from the catalog;
no user-facing direction concept;
progress tracked per target language;
`net.spross.app` / Spross branding; pre-production -- no data-format preservation.

**Engine APIs name the rule, never the rendering.**
A kern type or function says what may be shown and why, never where it lands on screen:
`EmojiCue { Upfront, OnReveal }` (the leakage rule),
not `EmojiPlacement { Prompt, Reveal }` (a layout that would go on compiling while silently lying
the moment the app moves the element).
Screen positions, sizes, and which face of a card something rides on are the platforms',
except layout data both platforms draw from, which lives in kern once
(`net.spross.kern.design`: `TreesLayout`, `TreePicture`, `TreeRise`, `ConfettiFrame`, `SegmentsBar`, `ActivityBars`, `AreaBar`) so the two phones cannot stand the same thing differently;
a platform there only issues the draw calls and runs the clock.
The same test applies to snapshot fields.

**The contract states the rule, the declaration states the detail.**
A number, a field list or a signature belongs on the type that carries it;
what stays here is what no single declaration can say --
a decision someone made, a rule that spans several of them,
or a bug a restatement would bring back.

The engine's own semantics are below. Each element the learner meets has a page of its own, engine and app rules together:
`../docs/review.md` (what a prompt shows, the turn, the card on screen),
`../docs/scheduling.md` (the evidence behind FSRS-6 and the retry ladder),
`../docs/audio.md` (when and how a word is spoken),
`../docs/placement.md` (starting a box grown),
`../docs/watch-and-widgets.md` (the wrist and the tiles);
and the machinery behind them:
`../docs/snapshots.md` (the box document and the watch/widget wire),
`../docs/sync.md` (the box between devices: the account, the wire, the server),
`../docs/build.md` (what crosses to Swift, Android and the web).
The one engine rule that is not the box's own work is the seam to an outside chat assistant:
`Briefing` writes what it may be told about a learner
and `Harvest` reads back what it sends home;
`WordListFile` reads the same pairs out of a file — a saved chat answer or another app's word list;
where those two surface is `../docs/design.md`.

## 1. Languages & profile

- Profile = (source, target), source != target.
  `Catalog.availableTargets(source)` answers only for a declared language --
  an undeclared one is a caller that skipped the launch query, `coveredSources()`.
  `defaultSource(device)` falls back through the device language, `en`,
  and the first covered source, **so no device locale can throw at launch.**
- `LanguageChoices` owns the pair a learner picks:
  neither picker hides the other's pick,
  so choosing the language the other side holds SWAPS the pair rather than refusing the tap.
- **Chrome reads the profile's KNOWN language**, falling back to English;
  the immersion subtitle asks `hasChrome` instead,
  because absent means no subtitle, never an English one.
  Mapping a returned code to a `Locale` or string table is the platform's.

## 2. Card -- derived, language-symmetric

`Card` and `Realization` document their own fields (`model/Card.kt`);
the rules the declarations cannot state are here.

- Cards derive at load from the catalog join; **never persisted**.
  The learner's own words are the one other source (section 6) and follow every rule here.
- **Identity is the slug alone** -- globally unique across areas, lint-enforced
  (`../catalog/README.md`).
  `area` and `kind` are presentation metadata the content may restructure freely:
  moving or reclassifying a concept keeps its schedule.
  `components` are card ids (bare slugs).
- **Join rule**: emit iff both TARGET and source realize the concept.
- **Merges**: a prompt more than one concept shows stands for all of them, from either side --
  sw `ndege` is Vogel AND Flugzeug, de `gehen` is kwenda AND kutembea --
  so every concept it stands for answers it fully (`TurnGrading.grade`),
  and the review credits every met card showing that prompt in that direction with the same rating (`TurnState.sharers`, `SessionRun`).
  Where both sides are shared (fr→es `langue` → `lengua`) the cards move together;
  where only the answer is shared (Arm → mkono, Hand → mkono) each prompt stays its own card's review.
  Keyed on what the learner SEES, so citation conventions
  (de noun capitals, en `"to "`, sw `ku-`) keep noun/verb homographs apart.
- **Grammar display is target-side only**:
  the plural line and the article coloring render for the target realization alone
  (`model/DisplayText.kt`).
  The plural line belongs to the reveal, whichever side the target word stands on (`Question.Closing.plural`).
- **The reveal's family line** excludes every form already standing on screen
  (`alternates`) -- otherwise the reveal offers the learner
  the very word they are looking at as though it were another one.
  It offers every tagged form that also answers the prompt, each with its marker
  (`teacher` reveals `also: die Lehrerin ♀`), so a form is met before it is ever asked.

## 3. One schedule per card, cycling presentation   (user ruling 2026-07-22)

**ONE FSRS schedule per card, keyed by card id** (ids never contain `|`);
a shared prompt books its answer on each card that shows it (section 2, Merges).
No per-role or per-form scheduling --
production, recognition and hearing are PRESENTATIONS of the same memory,
all feeding the one schedule ("every answer event is an FSRS review" holds).

- **PRODUCE**: prompt = source text (+ female badge when marked), typed answer in target.
- **RECOGNIZE**: prompt = one target form, its meaning **picked off options** (section 6) -- never typed.
  Phrases alternate too: sentence recognition by choice is legitimate comprehension practice.
- **HEAR**: prompt = the target spoken, nothing on screen; the answer is the meaning, typed in the source or picked off options.
- **A role is read only as its shape** (`TurnShape`):
  which language the prompt stands in, whether it plays by ear, whether it may be typed.
  Every turn rule reads those three choices, never the role (`RoleShapeTest`),
  so two roles that share a choice cannot drift apart on it,
  and each side of the card -- the target word, the meaning -- is built once,
  shown and said the same whichever role put it there.
- **Role resolution** is a pure render-time function of `(log.count, arrived, audible)`:
  - First exposure (`count == 0`) is ALWAYS recognition --
    the learner cannot produce a word never seen;
    the target is PROMPTED first, spoken but WITHOUT its emoji (the cue rule above),
    and the reveal after the pick teaches the meaning.
    A wrong pick's Again lands in the single learning step (section 5),
    so the word returns at the END of the session as the typed production attempt below.
  - The second review (`count == 1`) is ALWAYS production --
    seen once, now attempt it (ruling 2026-07-22: both hash parities).
  - From `count == 2` a word still landing alternates Recognize (even count) and Produce (odd count),
    and one past the growing bar (section 5) cycles Produce, Recognize, Hear by count
    (user ruling 2026-11-01) -- asking by ear WITHDRAWS the meaning, which a landing word cannot spare;
    a device that cannot say the word asks that Hear turn as Recognize.
    In both cycles Recognize follows Produce, so a missed Produce is asked next as the easier question
    (user ruling 2026-12); no per-card offset -- words joining and lapsing at different times keep the box out of step.
- **Choice turns** (`TurnAnswer.Chosen`): recognition always, and past the settled bar (`SETTLED_STABILITY`)
  every other produce or hear turn (`turnAnswer`), are picked off options instead of typed;
  a word under the bar is always typed (`../docs/review.md`).
  The options are in the language the answer is in -- target words for a produce turn, meanings otherwise.
- **Form rotation** on recognize and produce prompts; a hear turn plays the citation (`../docs/review.md`).
- **The target is spoken with its article; the source is not** (user ruling 2026-08-21).
- **Emoji cue**: `emojiCue(role, growing)` answers WHEN the picture appears,
  never whether or where:
  **Upfront** iff the prompt stands in the source and the word has not landed (section 5),
  **OnReveal** everywhere else --
  **the first exposure included** (ruling 2026-08-07).
  Why each branch falls where it does is `emojiCue`'s KDoc.
- Composition is **role-agnostic** -- plans carry card ids;
  the role of each entry is resolved at render from the card's log count.
- Scheduling keys are source-agnostic -> **switching source preserves every schedule**.

## 4. Denomination -- everything in cards

One schedule per card -> one review touches one card.
**Every user-facing count** -- the due ring, "x neu", active, the widget -- **is in cards**;
the day counts alone (`answerDays`) count answer EVENTS.

The numbers themselves are not one table:
the tunable ones are `BoxConfig`'s fields,
and the rest are private constants beside the rule each serves
(`SessionComposer`, `TodayReport`, `net.spross.kern.listen`).
`BoxConfig.product()` hands the shipped calibration out as a value,
because Kotlin default arguments do not cross the ObjC boundary
(`StoredBox.join` re-applies it to every loaded box).

## 5. FSRS-6

The evidence behind the model and the ladder is `../docs/scheduling.md`;
the numbers behind each setting are on `BoxConfig` itself, and the three stability bars in `box/StabilityBars.kt`.

- **ONE ALTERNATING ladder, `stepsSeconds`, shared by Learning and Relearning**
  (user ruling 2026-09-02) --
  a brand-new word and a lapsed one wait on the same cadence.
  Each `Again` climbs `stepsSeconds` (`FsrsScheduler.stepOutcome`)
  instead of resetting to its first entry, capped at the ladder's last step.
  The product ships `[10m, 1d, 10m, 3d, 10m, 7d, 10m, 30d]` --
  minutes and days alternate, so a word that will not stick comes back
  at most TWICE in any day while the gaps between pairs widen.
  The last step is a MONTH rather than a week --
  a word still missed after four same-day pairs is a leech,
  but the box never suspends on its own, so the ladder parks it within reach.
  `Again` is the ONLY rating that stays on the ladder:
  `Hard`, `Good` and `Easy` all graduate to Review immediately.
  High on the ladder that hands a `Hard` a SHORTER interval than another step would have.
  **No in-session lapse retry** (breadth ruling 2026-07-22):
  the run a card lapsed in does not wait for it
  (the watch alone folds enough misses back into a round, `../docs/watch-and-widgets.md`);
  by role resolution (section 3), the retry that follows is the typed production attempt.
  Suspension is the learner's own call -- `setSuspended`, reversible from the Box.
- **A graduated interval floors at one day.**
- **Hard is for an answer that came back damaged or a real struggle, never for a lucky one** (user ruling 2026-12-21):
  under the shipped weights a rating moves FSRS difficulty by `w6·(3−G)` damped toward 10,
  and its pull back toward the start (`w7` = 0.001) is next to nothing --
  so a Hard raises difficulty for good (2.1 after a first Good, 4.8 after one Hard, 6.5 after two),
  no Good ever lowers it, and only an Easy brings it down.
  A high difficulty both shortens every later interval and marks the word struggling until it settles (`Statistics.isStruggling`, difficulty 7 and up).
  Hard is booked only where the learner's own answer was imperfect:
  a typed typo (`Match.producedRating`), a retype after the reveal (`TurnMachine`),
  on a pairs board the face wrongly picked as a partner (`PairsBoard`),
  and a right pick that took four Easy windows (`ChoiceGrading`): a merely slow tap on a small screen is no evidence the word is hard,
  so Good covers a wide band, and its longer push suits breadth.
  A game whose finds are partly luck books Good or nothing, never Hard (`MemoryGames.book`): luck evens out in stability, not in difficulty.
- **TWO growth bars, not one**:
  `GROWING_STABILITY` (`Statistics.hasArrived`, facade `BoxEngine.hasArrived(state, cardId)`)
  is gate (a) -- stability >= 6 days, whatever the FSRS phase (user ruling 2026-10-04):
  one forgetting is normal, so a lapse un-lands a card only where its post-lapse stability falls under the bar.
  That bar gates phrase unlock, the letter drill's pool (section 6),
  and picks the support a word gets while it is still on its way in (section 3).
  `SETTLED_STABILITY` (`Statistics.hasSettled`, facade `BoxEngine.hasSettled`)
  is a later, stricter DISPLAY bar -- 25 days, also stability alone --
  behind the progress-UI split, the settled badge, the area-complete mark, the day tallies,
  the words a brief hands over as known, and the word scramble's pool.
  Deliberately distinct.
  `MATURED_STABILITY` (120 days) splits the settled words for the tree's fruit and nothing else.
- **A placed card is the one schedule not replayed from its log alone**:
  a placement seeds the cards of the areas it covers, and the phrases built from their words, in Review (`CardSeed`) and its answers replay from that seed (`../docs/placement.md`).
- **Weight optimization stays out of scope.**

## 6. Box / Session semantics

- **A turn that is not typed is picked, never self-graded** (user ruling 2026-12):
  the prompt stands alone for a recall pause (`ChoiceGrading.recallPauseMs`), then four tiles come up --
  the answer and three box words ranked so only meaning tells them apart (`ChoicePool`, `MultipleChoice`),
  never a word that would answer the prompt too.
  `ChoiceGrading` books Again for a wrong pick, and a right one by the clock from the tiles' arrival: Easy when fast, Hard when far too slow, else Good (section 5 on Hard),
  and the picked tile wears its pace (`ChoicePace`: a bolt for Easy, an hourglass for Hard) on the phones and the watch alike,
  one table with the watch, so Easy is earned rather than chosen;
  a pick is the only way on (no "don't know": a guess is an answer), and the card opens on the answer after every pick.

- **A board of pairs stands in for several turns** (`SessionStep.Board`, user ruling 2026-12):
  `PairsPlacement` puts one in place of the next card once enough answers have passed,
  over four to six words answered at least twice from the next stretch of the queue, mixed across struggling, learning and settled;
  `PairsBoard` grades each card once: the cue of a wrong pair Again, its wrong partner Hard,
  a clean pair by the clock on `ChoiceGrading`'s table (two picks, the faces still open as the reading) -- Easy when found fast, Good otherwise,
  and `SessionIntent.AnswerBoard` books them and takes them out of the queue.

- **A turn is a machine, not a screen** (`session.TurnMachine`):
  one produce/recognize turn is immutable state plus `reduce(state, intent, nowEpochMillis)`,
  and **the learner's TEXT is never in the state** --
  the platform owns the field and hands text in through intents.
  Every rule about what that text is worth is the engine's.
  The beats, the write-out and the recall span are the KDoc on `TurnMachine` and `CopyStep`.

The engine also owns budgets and the growth-reserve formula, the silent answer drop,
the extra round, endless, the urgency order (`Urgency`), statistics, streak forgiveness,
deterministic orderings, and the `yyyy-MM-dd` day key. Beyond those:

- **The streak is one commitment across every target language.**
  A day's answers are counted off the review logs
  (`answerDays`, keyed `yyyy-MM-dd` in the CALLER's zone)
  plus the drill answers a closed run booked to its day (`BoxState.drillDays`, `BoxEngine.bookDrillAnswers`),
  so `BoxEngine.statistics` and `BoxEngine.activityWindow` take
  `otherLanguagesAnswerDays` and merge them with THIS state's own
  via `mergeAnswerDays` before walking the streak.
  Suspended and unjoined schedules count too: the answer really happened.
  A round's budget reads reviews alone (`answersOn`), so drilling never eats the day's round.
  Every other bucket (`activeCount`, `dueCount`, the areas) stays scoped to the join in view.
  `WidgetSnapshotBuilder.build` takes the same parameter (`../docs/snapshots.md`).
- **Introduction is the card's first answer**, never its composition into a round —
  budget accounting relies on this.
  `queued` holds card ids, stored oldest-queued first;
  queued cards lead composition **most recently queued first**
  (`Growth.queuedEligible` reverses the list),
  respect the per-round cap, and unqueue at introduction.
  Zero-component phrases follow seed order, never the unlock fast path.
- **Related words arrive together.**
  Seed order runs an area's related words side by side (spoon, fork, knife),
  so a round introduces them together and the learner meets them as a set to relate.
- **Intake is bounded per round, and by nothing else.**
  A round's worth of first sights, across EVERY composed round and including queued cards.
  **Nothing throttles on how shaky the material is,
  and nothing on how far behind the box has fallen** --
  neither predicts retention (`../docs/growth-evidence.md`).
- **Phrase unlock** reads each component's schedule **by card id** --
  join- and source-independent, so a source switch can never re-lock phrases.
  Components with no TARGET realization are excluded from the gate.
  Gate: not suspended, and growing (section 5) -- the predicate, never a restated threshold.
  It gates INTRODUCTION alone;
  the sentence scramble arranges the whole join,
  since handing a phrase's own words back in the wrong order asks for syntax, not the words.
- **Due order is day-bucketed, then shuffled**:
  reviews drain the oldest overdue DAY first for backlog fairness,
  but inside a day the order is a hash,
  seeded with the card's OWN due day so the function stays pure
  and the bucket still reshuffles from one day to the next.
  Introduction order is untouched: new cards still arrive in seed order.
- **A plan names each part for what it is**:
  `reviews` (due), `ahead` (not due, pulled forward),
  `unlockedPhrases` and `newCards` (never answered; `newCount` counts both).
  `SessionPlan.queue` is the run in order --
  due work, then warm-ups, then unseen words --
  and callers build their queue from it.
- **A round shorter than `SESSION_FLOOR_CARDS` is filled out** (user ruling 2026-07-30):
  topped up with reviews pulled forward --
  honest FSRS reviews, never extra new words, which are capped per round on purpose
  (`../docs/growth-evidence.md`).
- **A long round can be taken short** (user ruling 2026-08-20):
  a strict PREFIX of the round the day promised,
  so it inherits the day-done question with it.
  `SHORT_ROUND_CARDS` **is** `SESSION_FLOOR_CARDS`:
  the floor is what a day has to hold before it counts as worked,
  so a learner who only takes the short round still closes the day.
  Below the offer threshold nothing is offered.
- **A quiet day is built, not found** (user ruling 2026-08-01):
  with nothing due, half the floor at most is held for cards coming due inside tomorrow
  and new words take the rest.
  **The pull-aheads supplement the new words, they never lead** --
  a round of first sights with a few known words mixed through is the intended shape,
  and an exhausted catalog still opens a round.
- **A day can be over** (user ruling 2026-08-01):
  nothing due, nothing coming back soon, and a round's worth already answered.
  **Nothing composes past that, queued cards included** (user ruling 2026-08-03):
  queuing IS an explicit ask, and the round the learner opens is where it is answered.
  **A word on a learning step is the day's own unfinished business** (user ruling 2026-08-03),
  and that span is rolling rather than a calendar edge.
  Only the QUESTION of whether the day is over moves --
  a round carrying a returning word is an ORDINARY round.
  "Today" and "tomorrow" are local-calendar questions and `composeSession` takes `tzId`;
  the returning span is the one deliberate exception.
- **No surface derives a card's standing from a raw phase** --
  the engine reports the stage (`GrowthStage`),
  and every listing carries it whole (`CardRowState.Standing.stage`, an `ActiveStage`).
  **The color a stage wears is the same fact, extended to drawing**:
  `CardRowState.Standing.swatch` resolves it once, off `net.spross.kern.design.Palette`,
  so a row's badge and the shelf's progress bar read the identical color on both platforms.
- **Queuing and unqueuing act on the area, never a single word,
  except where a search reached that word by name**:
  `BoxEngine.queue`/`unqueueArea` are the shelf's own controls, and which one it offers is `ShelfControl`;
  `unqueue` alone (single card id) exists for the one context that names a word.
  `CardRowState.Queued.removalOffered` and `QueueOffered` both gate on the same
  `queueOffered` context flag.
- **A composed session never refills** (user ruling 2026-07-29): the plan IS the run.
  Nothing joins a run under way now;
  endless practice (explicitly asked for from the summary) is where late cards land.
  The due queue therefore feeds counts, rings and fresh pulls only.
- **One composer for every round** (user ruling 2026-08-03).
  **User agency decides WHICH round opens, never what goes in one**:
  the caller names a round the box already has rules for,
  and no size, budget or flag crosses the boundary.
- **Join filter inventory**: composition, the due queue, dueCount, statistics, exposure
  operate on cards that join the current profile;
  the unlock check and `answer()` history reads operate on raw schedules by id.
  Non-joining schedules and queued entries are kept **inert**
  (never pruned; both revive on switch-back).
- `answer(cardId, rating, nowMillis)` on an unknown id leaves the state untouched.
  `SessionPlan` carries a `joinStamp` (source, target, catalog fingerprint);
  a stale run recomposes as the round that opened it (`SessionOpening`).
- **"Which words does the learner already hold" is an engine question**,
  answered once by `BoxEngine.arrivedCardIds`.
- **A drill run is a pure machine too** (`net.spross.kern.trainer`),
  and **one injected `Random` per run** feeds every draw,
  so a seeded run is reproducible end to end.
  Drills book no reviews and their storage keys are byte-identical across the two stores (`DrillBookings`).
- **Listening is a playlist over the learner's own words** (`net.spross.kern.listen`) --
  target word, meaning in the source language, then the target again.
  Hearing a word does not introduce it --
  `ListeningRun` holds no `BoxState` at all, so a run books no review, moves no streak and can be closed at any moment.
  It asks nothing, so it has no end screen and laps until closed.
  The pool, the ladder, the deal, the beats and the bedtime fade are the KDoc in `net.spross.kern.listen`.
- **The memory game plays the owner's words face down** (`net.spross.kern.memory`) --
  solo or pass-and-play, the owner's learned words beside their translations in one language the table picks.
  The first half of a board's pairs, in the order found, are found by knowing the word, so each met word among them books Good;
  the later pairs fall by elimination and a With Pictures pair matches by its shared picture, so those count to the day only, as do words not yet met,
  which a game never introduces (section 5 on Hard).
  The deal, the mix, the faces and the turn rules are the KDoc on `MemoryPool` and `MemoryGame`.
- **Reminders are opt-in and minted here** (`net.spross.kern.reminder.Reminders`) --
  at the learner's set times or the times they habitually start practicing, several a day where they practice several times;
  a reminder already answered is dropped, and ignored ones thin out and then stop.
  Past the morning, a reminder on a day the streak still owes speaks for the streak in the home card's lines,
  and on the day after the bridge it is the last call to save it.
  The platform reposts `Reminders.plan` on every save.
- **Leniency is safe only to the extent the catalog can disprove it.**
  The typo budget forgives a slip,
  and `CatalogAnswerGrader` withdraws that credit wherever the typed form
  is really another concept's word.
  A drill grades with the same budget and refuses a slip that names another number.
  The pipeline and the budgets are `AnswerNormalizer`'s, the value check `DrillGrading.otherNumber`'s.
- **`Match.producedRating()` is the one place a produce match becomes a rating** --
  both apps call it rather than re-deciding the mapping.
- **Own words** (`OwnWord`, `OwnWords`, `BoxEngine.addOwnWord/updateOwnWord/removeOwnWord`) --
  what the learner writes when the catalog has no word for what they need.
  They are the second and last source of cards,
  and the only CONTENT the box document holds:
  every other card is re-derived on load.
  Their ids carry an `own:` prefix and their area is fixed,
  so a catalog that grows can neither collide with the learner's words nor reclaim them.
  `removeOwnWord` is **the one deletion that reaches a single word**,
  and it reaches own words only.
  A word written in only ONE language is a **suggestion** (`OwnWord.isSuggestion`):
  it joins no card and is never scheduled;
  `addedAt` is stamped by `addOwnWord`, never by the caller.
  **Which of the three a word is, is the WORD's answer and never the open profile's**
  (user ruling 2026-09-16):
  two languages or more is a pair, whatever pair is on screen.
  What the profile decides is whether it can be STUDIED
  (`OwnWord.joins`, which is what `OwnWords.cards` emits a card for).
  An entry with a comment and NO language at all is a **remark** (`OwnWord.isRemark`):
  a note that names no word.
  The three are disjoint and exhaustive (`isPair`, `isSuggestion`, `isRemark`),
  and `Feedback` keeps them apart everywhere it lists them.
  `updateOwnWord` rewrites one in place, **keeping its id** and with it the schedule,
  the queue slot and anything filed against it.
  It keeps `addedAt` too: that records when the word was written.
- **The catalog catching up** (`CatalogMatches`, `BoxEngine.mergeOwnWord`) --
  a word the learner wrote because the catalog had none,
  beside the catalog word that has since landed.
  A match needs one side spelled EXACTLY as the catalog spells it
  (`teaches`, `accepts` and the articled form count), or both sides leaning;
  `MatchSide` says which agreed, and only `Both` is offered ticked.
  Own-word cards are never matched against each other.
  Merging keeps the progress:
  **the longer log wins, whole, and the two are never folded together**
  (user ruling 2026-09-16) --
  two records of learning ONE word replayed as one would overshoot stability.
  A tie goes to the catalog card.
  Suspended if either was, the queue slot moves across,
  and a merged suggestion queues the catalog word in its place.
  The fuzziness is `FormLikeness`, shared with the arrival matcher and deliberately NOT with
  grading: they share the distance and not the budget (`TypoBudget`).
  `clearFeedback` is the bulk deletion, and it reaches the OUTBOX rather than the words:
  every suggestion, every remark and every filed report go together.
  A word written in both languages is never cleared -- it is a card with progress on it.
  `Feedback.clearableCount` is what a clear comes to.
  Suspending reaches a card the box has never asked --
  which mints a New schedule carrying nothing but the suspension;
  unsuspending one that was never answered DROPS that schedule,
  since growth only ever reaches a card with none (`Growth.isIntroducible`).
  In a session, `SessionIntent.SuspendCurrent` does it without a rating.
  `BoxEngine.reset` is the destructive fresh start --
  schedules, queue and tallies go; the join, the configuration, the own words and the reports stay.
  `BoxEngine.forget` is the same idea aimed at ONE card:
  its schedule goes, the card and its report stay,
  and the day counters stay too since they carry no card ids.
  **Clearing what the box KNOWS must never delete what it HOLDS.**
- **Reports** (`ReportedIssue`, `Feedback`, `BoxEngine.reportIssue/dismissReportedIssue`) --
  what the learner says back about the catalog.
  Whatever they had typed is carried along.
  `BoxEngine.flagRecording` files one heard recording in a tap, as a `Feedback.recordingNote` joined to the report on file.
  Reporting is **independent of `setSuspended`** and neither verb implies the other.
  A report needs no schedule -- reveal comes before the first answer.
  `Feedback` renders the suggestions, the notes and the reports as text --
  three sections, never one -- in kern rather than per platform,
  because a report is an INTERCHANGE format.
  `BoxState.lastExportAt` (set by `markExported`) is what "only what is new" measures against.
- **`Legal`** -- the addresses Spross publishes about itself.
  The one place both apps read them from.

## 7. Testing & gates

- **Catalog tests split three ways, by who owns the expectation.**
  `CatalogFixtureTest` (commonTest, synthetic `Fixture.kt`) pins exact values --
  the test owns its input.
  `CatalogLintTest` (jvmTest, real catalog) validates content *rules* without pinning values.
  `RealCatalogJoinTest` (jvmTest, real catalog) keeps only join *rules*,
  each derived from the catalog or exercised through a representative entry.
  Never pin real-catalog field values or totals:
  an ordinary authoring edit then reads as a join regression.
- `PaletteParityTest` (jvmTest) holds every hand-copied palette to `Palette`;
  its KDoc owns that rule.
- **A deliberate content change is allowed to move the tests that pin it.**
  Pinned expectations say what the drill teaches,
  so changing what it teaches SHOULD move them --
  contorting the content to keep them byte-identical
  inverts which of the two is the source of truth.
  Move the expectation and say so in the commit;
  the zero-test-edit bar belongs to REFACTORS.

## Rejected designs

Roads not taken -- never built, so there is no diff to find them in.
What was built and later removed is git's to remember.

- **Typed recognition** (user ruling 2026-07-22): recognition is picked off options, never typed.
  Phrases alternate too.
- **Homonym disambiguation as content**: a per-realization `sense`/`gloss` string and a
  concept-level `homonymOf`/`disambiguator` link.
  Both rejected -- every concept a prompt stands for answers it, so no sense needs naming.
  Also rejected: emoji-as-cue -- a merged pair merges on one meaning and wears one picture,
  leaving the cue silent exactly where the ambiguity bites.
  Also rejected: cluster-wide grading leniency IN THE PRODUCE DIRECTION
  (accepting any cluster member teaches away the distinction).
  A shared prompt credits every owner (section 2): the merge is that language's own.
  Also rejected: suppressing/deferring a cluster member
  (breaks composition determinism, and the collision returns once both are learned).
- **Number word tables in the catalog** (`catalog/numbers/<lang>.json`), assessed 2026-08:
  the packs are module-level objects in the `trainerPacks` registry,
  reachable from `Numbers.pack(language)` with no catalog in hand,
  so authored tables would make the registry a function of a loaded catalog
  and reach every sweep;
  a reading is generated, never authored,
  and `numberNotes` is the one place a language's irregularities get said in words
  (`../catalog/phrases/README.md`).
