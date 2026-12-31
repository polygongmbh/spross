# Spross — app design
The app-layer rules both phones answer to, and what of them the web app holds: what the app composes, how an answer is asked, graded and shown, the window and the visual language; copy is `../scripts/strings.py`'s, and one screen's layout, element order, sizes, timings and inventories are the code's, not this page's.
Neighbors: the review card `review.md`, drills `drills.md`, the wrist and the tiles `watch-and-widgets.md`, audio `audio.md`, engine `../kern/README.md`.

## Persistence

- One document per target language, saved after answers, at session end and on background —
  an answered review is never only in memory.
- Calibration is the build's, never a figure the learner tunes (`snapshots.md`).

## Profile & onboarding

- Onboarding has three pages: the name and pair, how much of the target the learner already knows, then the areas to start with (`OnboardingPage`).
  Only the end of the flow commits, after the placement check and starting areas (`placement.md`).
  First-round coaching teaches each review card in place, the placement check's included (`SessionCoach`, `Coaching`).
- The feature tour (`FeatureTour`) opens once on the first arrival at Home and again after an update that ships a new highlight,
  and stays reopenable from Settings.
- Onboarding copy teaches where things are and what to do there, not what the app believes,
  naming each stop by its screen's name (`OnboardingTourStop`).
- An imported word list (Anki, Quizlet, CSV) is reviewed like the companion's words before it goes in as own words.
- Importing a backup on a first run skips onboarding and asks no confirmation: it brings its own pair and replaces nothing.

## Chrome & copy

- Chrome copy, its keys and how it speaks are `../scripts/strings.py`'s.
- **A screen reader speaks what learning needs** — prompts, answers, verdicts, corrections, controls —
  and stays silent on visual cues, counters, progress and decoration.
  A word's speaker is an action on that word, not a stop of its own.

## Presentation model in the UI

**Practice means typing.**
Writing the word is the recall the box schedules;
picking off options is the way for three cases:
a first exposure, a recognition turn, a settled word's untyped produce or hear turn (no field at all).
A learner who does not want to type checks a blank field, which shows the answer and counts as a miss.

- Which turn a card asks, and what it earns, is `review.md`'s.
- A choice turn draws the drills' choice tiles and no "don't know" — a guess is an answer (`review.md`); Easy is earned by picking fast, never named.
  Nothing on screen wears an FSRS rating's name.
- A card's text stays centered whatever else it carries.
  A picture's slot is held whether or not the picture is in it, so a reveal never reflows the words.
  A picture that would answer the question is withheld until the reveal (`CardEmoji.Cue`).
- A prompt several concepts share takes any of their answers, and the reveal names the rest; no label tells them apart.
- Grammar (plural, Swahili noun class, article color) renders target-side only; the plural line waits for the reveal on every turn.
  Where the plural does not already show it, the class stands on that line in the rules sheet's own notation (`NounClass`), so the learner finds its row there.
- **The plural line opens the rules behind it**: where the learned language's rules sheet has a section for that mark (`RulesTopic`),
  the line is a link to that section alone, the whole sheet a tap further, and the first round says so once, as an aside on the first card that links (`CoachLine.Rules`).
  The sheet is reachable from Home and the Box too; it is reading matter, never assigned, scheduled or graded (`../catalog/rules/README.md`).
- Drill cards wear the same face (`drills.md`).
- A board of pairs draws its faces on the choice tiles, two columns, each face read aloud in its own language;
  a screen reader taps through it like anyone else, the selected face announced as selected, and a Next stands in for the closing beat.
- **The memory grid is playable by ear**: each card is named by its row and column, a turned card speaks its face in its own language,
  a found pair and a passed turn are announced, and under a screen reader a miss stays up until the next flip rather than on a timer.
  On a shared board every player plays in their own ink (`MemoryGame.ink`), and a found pair wears its finder's ink and name, read out with it.
  The board shows whose turn it is where the players look: the face-down cards wear the current player's ink,
  and after a found pair the turn line says that player goes again (`MemoryGame.goesAgain`).
  **The board plays like a game**: a found pair springs up, a miss shakes, two or more pairs in a row are called out on a closed board (`MemoryEffect.Matched.run`),
  and a cleared board throws confetti with the cheer, crowning the winner on a shared board.
  With the system's animations off a card changes face without the flip, and none of that motion runs.

## Review UX rules

These bind every surface that asks for an answer, drills and the placement check included.
A surface that asks the way an existing one does reuses that component with a parameter;
a second component takes a parameter tried and found not to fit.

- **A tile's look changes in the shared component** (`AnswerTile`, drawing kern's `TileLook`), for every surface at once:
  choices, pairs and memory cards are one tile, and a surface adds only its content.
- How a verdict looks, sounds and feels is kern's, one table both phones read:
  the field's ink and checkmark (`FieldVerdict`), the chime and the tap (`ToneKind`),
  when the card opens (`Question.opens`), when a beat may run (`Cue.ArmAdvance`),
  and how the answered control moves (`VerdictMotion`): a right pick or clean answer springs, a wrong pick shakes.
- Only one hint stands on the card at a time.
- The text field is focused the moment it appears, and every step keeps a way out.

## Counts & sessions

- Sessions are composed, never configured.
  **The plan is the whole run**: the bar on screen is a promise,
  so nothing joins mid-session unless in endless mode.
- **A round too long for the evening can be taken short:**
  due work alone, a round's worth, no first sights,
  offered only while it differs from the full round.
- The summary shows the tree kern raises (`RoundSummary.shownTree`, `TreeRise`) and nothing else decorative;
  with the system's animations off it is drawn finished and no confetti falls.
- **Only a record is called one**; every other number is just shown.
- **A finished stretch is celebrated, record or not** — confetti and the cheer together,
  on every round summary and wherever kern's `celebrated` says;
  a tap on the summary replays them, a return to the screen does not.
- **Stopping is the default at round end**, and going on the secondary choice.
  A day going badly says so and says why stopping is the better call.

## App structure

- **Three peer sections**: Home, Box, Settings.
  The tab bar stands on those three and on nothing else.
- **Home** carries the day (`HomeSection`).
  - Where the day's card leads with something else (`DayLead`), it says why.
  - The streak flame is one grade (`BoxStatistics.streakHealth`), merged across every language,
    and every surface that draws a flame reads it.
  - The round card names what leads the round (due work or new words)
    and promises what the round will hand over: the capped count, never the whole pile.
    A day is called done only once it is worked and nothing more returns today (`../kern/README.md` §6).
- **The companion**: the box writes a prompt for an outside chat assistant (`Briefing`),
  and the words from that conversation come back, pasted or from a file, as own words (`Harvest`, `WordListFile`);
  only the new ones arrive ticked (`HarvestKind`).
- **The trees**: one per area, showing the box's shape and which areas are untouched — the unit is the area, not the word.
  Growth and drawing are kern's (`TreePicture`).
  Nothing moves; a screen reader hears each area's name and figures, and blossom differs from leaf in shape before color.
- **Settings** groups its rows by what they act on (owner, 2026-12):
  first the language in force — the pair, read-aloud and the reset of that language's box;
  then what holds across languages — reminders, the learner's name, sync with the backup beneath it.
  Onboarding is a first run only, with no way to restart it from here.
- **Box**: browse by area, queue words, unqueue, revive suspended.
  The area is the unit for queuing and unqueuing
  (`../kern/README.md` §6 owns the mechanics).
  - **Recently reviewed** words fill the search screen until something is typed,
    each with its latest answers, so a word just met is found without remembering it.
    Looking back moves no schedule.
  - **Own content**: a reported own word appears once, among the words;
    the reports list catalog cards only.
    Clearing empties suggestions and reports and keeps word pairs;
    behind an export it needs no confirmation.
    Catalog matches offer every own word the catalog now has for a merge
    (`CatalogMatches`, `../kern/README.md` §6),
    ticked where both halves agree and left to the learner where one differs.
  - **Own words** are what a search with no answer leads to,
    known side prefilled from the query.
    One side alone is taken as a suggestion.
    A growing catalog never collides with them; a box reset never takes them.
    Rewriting keeps the id; an own word is the only thing the learner can delete.
- **Reminders** are off until the learner turns them on in Settings:
  at their usual times (learned, `../kern/README.md` §6) or at times they set, as many a day as they choose.
  The system's permission is asked for at that switch and nowhere else;
  a reminder is a normal alert whose priority the system settings own.
  A delivered reminder leaves the notification list when the app opens or the box is saved.
- **Mid-round**, report and suspend are offered only once the answer is out
  (`TurnState.answerOut`).
  A report carries the typed answer along without asking about it,
  and reopens on the existing report.
  Suspending (`SessionIntent.SuspendCurrent`) asks no rating and shrinks the round total.
- **Android's Back** mirrors ✕ everywhere; inside a run the reference panel takes Back first.

## The web app

- **A web app a newcomer can start in** (owner, 2026-12), for whoever has no room for an app or will not install one yet:
  the pair and the tour, the Box's basics (sow or unsow an area, pause and wake a word), the day's round,
  progress kept in the browser from the first answer with no account, and links to both apps.
- **The core loop only**: onboarding, the Box's basics, the round and sync;
  mini-games, trees, listening and the widgets stay on the phones, so a change to them lands twice, not three times.
- **The round is the phones' round**, every rule from kern through the web app's facade (`net.spross.web`), none written in JavaScript;
  the browser keeps the backup document a sync carries, written after every answer and every Box change, and its import merges as the phones' does.
- Free in beta, English chrome first, on desktop and phone browsers, served beside the sync server (`scripts/web-app.sh`);
  its sync is `sync.md` § On the web.

## Wide windows

- How a window splits into panes and how large its type grows are kern's (`WindowPanes`, `TypeScale`).
- On a half-open foldable a sheet stands in the trailing half;
  lying flat it keeps the platform's placement, and an alert stays centered.
- Beside the system's vertical bar a presentation's margin is the system's container margin (`barAwarePadding`), which the system sets apart there.
- **Only a symbol that says what it does goes into a bar** (`BarSymbol`);
  an action that needs its words, like a summary's Chat about them and Keep practicing, stays a labeled button in the content.
- **A page's main button shows in the system's vertical bar too** (`alsoInSystemBar`):
  the iOS bar holds toolbar items only, so each way on that a symbol can say is declared on its button and repeated there.
- **A session's card keeps the whole width.**

## Design language

A noun's article wears its gender's hue (`Palette.der`/`die`/`das`, `Gender`);
a noun taking both genders (l'élève) stays neutral.
Colors come from `Palette` only.
A status icon is a `Mark`, one symbol in one color on each phone:
a screen picks the mark and never tints it, so no symbol means two things by color alone.
Kern owns semantic glyphs tied to domain concepts (`Drill.emoji`, `DrillPauseReason.emoji`, card pictures);
each platform owns celebration and chrome glyphs (`AnswerStreakMilestone`, empty-state stand-ins).
