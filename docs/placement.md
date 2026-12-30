# Placement — starting a box grown
The owner's rulings on letting a learner who already knows some of the target start with those words in the orchard, each with its why: the levels, the check, the seed, the areas to start with and the one flow that asks them; the mechanics are the KDoc on `PlacementLevel`, `PlacementLadder`, `Placing`, `PlacementCheck`, `PlacementCheckRun` and `PlacementFlow`.
Neighbors: the stability bars and the seed's replay `../kern/README.md` §5, how a placement travels `snapshots.md`, the pair's page `design.md` § Profile & onboarding.

## The ask (owner, 2026-12)

"The user should be able to choose their level when setting up a language,
with an assessment or just basic judgement and start with a grown orchard."

## Levels

- Four levels — Just starting, The basics, Getting by, Comfortable —
  and the top one reads "Fühle mich wohl" in German, not "sicher":
  it names how the learner feels in the language, not a mastery the check would have to back.
- Each level ends at a topic-group boundary of the catalog (owner, 2026-12):
  The basics through Describing, Getting by through Getting Around, Comfortable through At Home.
  Shares of the pair's words (a quarter, a half, three quarters) cut mid-group and matched nobody's intuition:
  the basics had no family or food, and getting by had organs but no directions.
  Each level's last group is marked in `catalog/areas.json`,
  and each level's row carries a small subtitle naming the groups the level adds, each with its icon, from kern.
- The basics are the shared start — First Steps, Building Blocks and Describing (owner, 2026-12-13, reversing basics through Building Blocks alone):
  those three groups are the start every learning goal shares,
  the words a learner builds and describes with before any topic.
- Not CEFR: the catalog is curated around situations rather than a syllabus,
  and its order is already the order the box teaches in.
- A level's word count is the pair's own, since coverage differs between pairs.
- The last group is never placed, so a placement always leaves something to learn.

## The check

- **The learner's level is the baseline, and the check refines it either way.**
  Learners misjudge what they know (Dunlosky & Rawson 2012, *Learning and Instruction* 22(4)),
  so the chosen level is where the check starts and the answers move it.
- **It searches from the baseline**: down by bisection, as far as nothing known;
  up in doubling strides, with no level ceiling, halving instead once a stride would reach the top area
  (owner, 2026-12, reversing a ceiling at the next level: "simple and effective without lots of hardcoded constraints" —
  going a bit further up for a learner who knows everything costs little).
  Sampling a few words per band is how vocabulary size tests work
  (Nation & Beglar 2007, "A vocabulary size test", *The Language Teacher* 31(7)),
  and the bands here are the areas, since the catalog's order is the box's progression.
  A walk one area at a time could not reach the bottom from a high baseline in a few words.
- **It asks on the session's card**, as a review's typed produce turn (owner, 2026-12: never a second review interface),
  graded, inked and revealed as a review does it.
  Production is the harder test: a word recognized but not yet produced is met again as a new word, not lost.
- **No self-grade, and only the first answer counts.**
  A review has no self-grade either, and a retype with the answer in view is practice, not knowledge.
- **A coarse sample is enough** because the seed corrects itself:
  a misplaced word's first review is an ordinary turn, and a miss lapses it onto the ordinary ladder.
- **Its answers are booked as the reviews they were** (owner, 2026-12, reversing "nothing is booked"),
  each at its own time through the session's own path, so the day, the heatmap and a sync count them:
  a word missed inside the placement is answered Again rather than seeded, so it comes back in the first rounds;
  a word known past it is answered Good, the strength any new word answered right gets, so it is not met as new later.
  A word known inside keeps its seed, which a Good this soon would only shrink,
  and a word missed past it stays new, since nobody has taught it yet.
  A word the learner has answered before is booked either way, as any review of it is,
  and a skipped check books nothing.

## The seed

- **A seed, not a history**: a placed card starts in Review at a seeded memory rather than from answers nobody gave,
  so the streak, the day tallies, the heatmap and the retention figures see nothing of it;
  only the check's own answers count.
- **Seeds fall from 150 to 45 days across each area, and the areas interleave** (owner, 2026-12):
  every area falls from its first word to its last,
  the seeded span comes due spread over months rather than in one wave,
  each review day mixes areas,
  and within an area the later words, where a placement is likelier wrong, come first.
- **The span tapers toward the frontier** (owner, 2026-12, replacing a cliff where the frontier's area was seeded as firmly as the first):
  the first placed area keeps the whole span,
  and each later one shrinks linearly to a fifth at the frontier, about 30 to 9 days.
  The edge, where the check is least sure, comes due within weeks and real reviews confirm or lapse it,
  while the core stays settled;
  past the edge, the check's booked answers carry what it saw.
- **A placed area is placed whole** (owner, 2026-12), its phrases and idioms with its words,
  so the box's count and the area bars read as a learner at that level expects.
- **Phrases follow their words**: each comes due a day after the last word it leans on,
  so the learner meets the words again before the sentence nobody has asked yet.
  Otherwise every phrase of the placed areas would unlock at once and lead the first rounds as new cards.
- A placed word counts as met everywhere — progress, the area marks, the boards of pairs, the memory game, a brief's known words —
  as settled in the core and as growing toward the edge,
  and its first answer is a review, not an introduction: that is the point of a grown orchard.

## One flow

- Setup, a language with no box and the Box's level row commit a level through the same flow (`PlacementFlow`):
  the level, the check, then the areas to start with.
  The check alone takes the full screen; the areas are a step of the screen that asked the level
  (onboarding's last page, a pushed step in the settings sheets), so the way back from them is back to the level (owner, 2026-12).
  Leaving the check early places by the answers given, or keeps the level where none were, and "Just starting" asks none.
  The level's button reads Next wherever a step follows it, its finishing label only where none does (owner, 2026-12):
  a check opening behind Start or Apply came without warning.
  A backup import, a restored box and a sync ask nothing.
- **Several areas to start with**, or none (owner, 2026-12):
  the picked ones lead the first rounds in the list's order, and none keeps the box's own order.
- **A completed check counts as onboarding's first round** (`PlacementFlow.opensFirstRound`):
  its answers are already today's reviews, so onboarding lands on Home; without check answers it opens the first round.
- **The level row stands in the Box** (owner, 2026-12, moved from the settings), since the level decides which words stand there:
  on top until the third day with reviews in the language, when a wrong level is noticed, and last on the page after.
  Days rather than rounds or words: several rounds fit in the first hour, and placed words count as met.
  It names no level, since the one chosen at the start goes out of date;
  its sheet opens on the level reached by then (`PlacementLadder.reached`), and only another level can be committed.
- **A level adjusts as well as places**: raising seeds what the box has not met,
  lowering takes back only placed cards nobody has answered,
  since a word answered since its placement is the learner's own progress.
