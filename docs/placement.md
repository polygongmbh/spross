# Placement — starting a box grown
How a learner who already knows some of the target starts with those words in the orchard: the levels, the check, what a placement seeds, how it is adjusted and how it travels between devices; the mechanics are the KDoc on `PlacementLadder`, `PlacementCheck` and `Placing`.
Neighbors: the stability bars `../kern/README.md` §5, the box document `snapshots.md`, the screens that ask `design.md` § Profile & onboarding.

## The ask (owner, 2026-12)

"The user should be able to choose their level when setting up a language,
with an assessment or just basic judgement and start with a grown orchard."

## Levels are floors in the pair's own word order

- Four levels — Just starting, The basics, Getting by, Comfortable (`PlacementLevel`) —
  each the whole shelves before the shelf boundary nearest a quarter, a half and three quarters of the pair's single words.
  Not CEFR: the catalog is curated around situations rather than a syllabus,
  and its order is already the order the box teaches in.
- The figures are the join's, not the catalog's: coverage differs between pairs, so each pair counts its own words.
- The floors count single words; a placement covers their areas whole (below).
- The last shelf is never placed, so a placement always leaves something to learn.

## The check

The learner's own level is the baseline, and a short check refines it either way (`PlacementCheck`, owner 2026-12).
Committing a level — setup, the new-language sheet, the settings row — runs one flow (`PlacementFlow`):
the check, then the areas to start with; Skip keeps the baseline, and "Just starting" asks no check.

- **The produce turn, with no self-grade.**
  Each word is a review's own typed produce turn on the session's card (`PlacementCheckRun`):
  the meaning stands on it and the learner types the target,
  graded, inked and revealed as a review does it: typos, `accepts` and merged prompts alike.
  A blank check ("don't know") is an honest miss, and a wrong word opens the card on the answer with the retype a round offers;
  the walk takes the first answer, so a retype is practice, never a pass.
  Learners misjudge what they know (Dunlosky & Rawson 2012, *Learning and Instruction* 22(4)),
  which is why a review has no self-grade either;
  so the chosen level is where the check starts, and the answers move it.
  Production is the harder test:
  a word that is recognized but not yet produced is met again as a new word, not lost.
- **Two words a shelf, searching the ladder from the baseline.**
  The range is the whole ladder, from nothing known to the shelf before the last;
  the first shelf asked is the baseline's last placed shelf, the learner's own estimate.
  While shelves pass, the next lies two shelves up and the stride doubles (+2, +4, +8, …),
  careful near the estimate yet able to reach the top (owner, 2026-12: going a bit further up for a learner who knows everything costs little);
  once a shelf fails — the baseline included — every next shelf is the middle of what is still open.
  Two known pass a shelf, two missed fail it, one of each asks a third;
  a shelf with fewer words is decided by the words it has.
  It stops once the range closes, and the result is the highest shelf passed — none where none was.
  Sampling a few words per band is how vocabulary size tests work
  (Nation & Beglar 2007, "A vocabulary size test", *The Language Teacher* 31(7)),
  and a doubling stride closed by halving is the exponential search an adaptive test narrows a bound with;
  here the bands are the shelves, since the catalog's order is the box's progression.
  A walk one shelf at a time could not reach the bottom from a high baseline in a few words.
- **Short.** At most 27 words, nine shelves of three,
  the most a search of the 53 shelves needs from any baseline with every shelf split;
  most checks take 6 to 18.
  Never the last shelf, which a placement never seeds.
  A check that reaches the cap first keeps what it passed, as "at least".
- **Nothing is booked**: no schedule, no log, no day.
  Leaving the check commits nothing; finishing it places the level it reached, which the learner can still change.
  A check that lowers a box already placed takes back only unanswered words, as lowering in settings does.
- **A coarse sample is enough** because the seed corrects itself:
  each area's later words come due first, and a miss lapses the word onto the ordinary ladder.

## A seed, not a history

- A placed word starts in Review at a seeded memory (`CardSeed`) rather than from answers nobody gave,
  so the streak, the day tallies, the heatmap and the retention figures see nothing of it.
  It is the one schedule whose memory is not replayed from its log alone:
  its answers replay from the seed.
- **The seed falls across each area, and the areas interleave** (owner, 2026-12):
  in word order from 150 days at an area's first word toward 45 at its last,
  each placed area's run a fraction of a step below the one before
  (word j of n in the k-th of K areas sits (j + k/K) / n of the way down).
  So every area spans fruit to settled blossom,
  the seeded span comes due spread over months rather than in one wave,
  each review day mixes areas rather than going through one area after another,
  and within an area the later words — where a placement is likelier wrong — come first.
  The difficulty is a first Good's.
- **A placed area is placed whole** (owner, 2026-12): its phrases and idioms with its words,
  so the box's count and the area bars read as a learner at that level expects —
  standalone expressions such as greetings name no words to follow.
  A phrase in a later area is placed once every word it is built from is.
  Such a card comes due a day after the last of the words it leans on — the words it is built from, or the word before it in the order:
  the learner meets the words again before the sentence nobody has asked yet,
  and following its words spreads these cards over the same months.
  Otherwise every phrase of the placed shelves would unlock at once and lead the first rounds as new cards, ahead of the next shelf's words.
- A wrong placement corrects itself:
  a placed word's first review is an ordinary turn, and a miss lapses it onto the ordinary ladder.
- A placed word counts as met and settled everywhere — progress, the area marks, the boards of pairs, the memory game, a brief's known words —
  which is the point of a grown orchard; its first answer is a review, not an introduction.

## Areas to start with

- After the check, every place that asks a level offers the areas past the frontier,
  in a box already learning only those with a card still to queue (`PlacementFlow.startAreas`),
  any number of them or none (`BoxEngine.start`):
  the picked ones are queued in the list's order and lead the first rounds,
  and none takes the areas in the box's own order.
- A level raised past a picked area drops just that one, since its words are placed.

## Adjusting

- One call places a new box and adjusts an existing one (`BoxEngine.place`):
  raising seeds the cards of the areas up to the new frontier, and the phrases built from their words, that the box has not scheduled or queued;
  lowering takes back the placed cards past it that nobody has answered or suspended.
  A word answered since its placement is the learner's own progress and stays.
- The box records the choice (`BoxPlacement`), so the settings row names a level and a count
  rather than guessing them back from the seeds.
  A reset clears it with the schedules.

## Between devices

- Seeds and the choice are optional fields of the box document, so no schema bump:
  an app older than placement reads past them, shows the placed words as unseen and refuses nothing,
  and the server's copy keeps them for the devices that read them.
- A merge keeps the later placement of a card and the later choice;
  an answer older than a placement wins over it, since the placement was made without it in view.
- A lowered level travels as a deletion record:
  each word taken back is marked forgotten at that moment,
  so the other device's older seed of it is dropped rather than restoring the level.
