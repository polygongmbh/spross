# Placement — starting a box grown
How a learner who already knows some of the target starts with those words in the orchard: the levels, what a placement seeds, how it is adjusted and how it travels between devices; the mechanics are the KDoc on `PlacementLadder` and `Placing`.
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
- Single words alone.
  A phrase's lesson is the sentence, so phrases stay unscheduled
  and unlock from their seeded words through the usual gate;
  the first rounds after a high placement bring those phrases in before the next shelf's words.
- The last shelf is never placed, so a placement always leaves something to learn.

## A seed, not a history

- A placed word starts in Review at a seeded memory (`CardSeed`) rather than from answers nobody gave,
  so the streak, the day tallies, the heatmap and the retention figures see nothing of it.
  It is the one schedule whose memory is not replayed from its log alone:
  its answers replay from the seed.
- The seed's stability falls linearly in word order, 150 days at the pair's first word to 45 at the frontier,
  so the back of the orchard stands as fruit and the frontier as settled blossom,
  the seeded span comes due spread over months rather than in one wave,
  and the frontier — where a placement is likeliest wrong — comes first.
  The difficulty is a first Good's.
- A wrong placement corrects itself:
  a placed word's first review is an ordinary turn, and a miss lapses it onto the ordinary ladder.
- A placed word counts as met and settled everywhere — progress, the area marks, the boards of pairs, the memory game, a brief's known words —
  which is the point of a grown orchard; its first answer is a review, not an introduction.

## Adjusting

- One call places a new box and adjusts an existing one (`BoxEngine.place`):
  raising seeds the single words up to the new frontier that the box has not scheduled or queued;
  lowering takes back the placed words past it that nobody has answered or suspended.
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
