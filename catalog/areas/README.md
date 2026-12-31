# What earns a slot, and where it lives
Whether a concept earns a card, how its realization is worded, which area it belongs to and what comes early, across every language file, with the research sources at the end.
Neighbors: the file format `../README.md`.

## What earns a card

**Every slot has to buy fluency.**
A card earns its place when it says something hard to pick up from natives and carries over to several everyday situations (`../../README.md` § What sets it apart);
of two entries serving one situation, keep the one whose words go furthest elsewhere.
Each card teaches something distinct: a word or phrase its neighbors already teach between them gives up its slot.

**A phrase has to teach more than its words** —
a word best learned inside the construction, an agreement, a case, possessive or inflection the construction forces, an idiomatic turn or one small function word —
since a phrase made only of known words is known already.

**Split a word out of a phrase rather than inflating the phrase**:
short phrases keep typing manageable and let the word be recalled alone.
`adjective` takes whatever is neither noun nor verb;
a word too marginal for its own card rides in as the bare collocation with its word,
and the phrase's `components` names only the side that has a card.

**A picture goes only where it cannot mislead**, since a wrong cue costs more than a missing one.
A loose picture stays as a memory anchor;
a picture that reads as another word, or repeats one the app or the area already gives a meaning, stays off.
A phrase takes its topic's picture; two distinct words in one area share one only when one names the other.

**`depicts` marks a picture that IS the word**, a concrete thing a player could name without the card,
because the memory face shows the picture alone; in doubt, leave it off.

**A card that has not earned its slot moves back with `../../scripts/catalog-move.py`; deletion is the owner's call.**
A move keeps every realization and recording, while a rename orphans the schedule (`../README.md`).

## How a realization is worded

**A realization mirrors the concept**: every word has a visible counterpart in the other languages, so a learner can work out which word did what.
A language without a literal match uses its own device for the same function; one with no such device carries the gap in `notes`.

**The majority sets the baseline**: lay all eight side by side and follow where most go, with no language as the fixed point.
A phrase takes the shortest everyday wording that is idiomatic and mirrors in the most languages.
A verb card stays a verb with at most a qualifying object, and a phrase card accepts no bare verb.

**A phrase fits one line** — about 38 characters of German, 42 of the others — because it also prints on the posters (`../../../sprachposter/`).

**An idiom mirrors meaning, not words** (`kind: "idiom"`, `idioms/`):
a pairing ships only where another language has a genuinely equivalent expression.
`notes` carries each side's literal back-translation as `Wörtlich: <back-translation>.` (in the reader's language, unquoted), since that gap is the teaching.

**Baked-in objects**: a verb carries its object in every language or in none.
The exception is a **merge**, one target word for two source concepts, where the merged language alone carries the disambiguating object (the homonym rule, `../README.md`);
first check whether the source concept is under-specified too, which usually puts the object in all eight,
and keep a side within `WidgetSnapshotBuilder.MAX_TEXT_CHARS` so it reaches the widget.

**An alternate the card TEACHES is knowledge; one it only ACCEPTS is a surface** (the fields are `../README.md`).
- **An accept says exactly what the card means.**
  A replaced wording that still does moves to `accepts`, so typed answers keep grading.
- **A second meaning answers through the text two cards share** (`SharedForms`, kern).
- **Spell the alternate out**: an abbreviation of a carried form goes in `accepts`; one that IS the everyday word goes in `teaches`.
- **English is authored in American spelling and vocabulary.**
  A British spelling goes in `accepts`, a British word in `teaches`, since knowing one word tells nobody the other;
  slugs and prose follow the American form unless it already names another card.
- **A register pair differs in the address alone**, its politeness particle equal across `text` and every alternate (lint).
  The scene sets the register `text` carries; only a phrase that travels between scenes carries both.
- **An inflected form is taught** as a tagged `form`, since the learner meets it and must recognize it;
  the other number is an accept where speakers use both interchangeably,
  and a speaker-gender form is accepted until its recording state matches `text`'s.

**Pick the word a speaker says**:
a typed answer that is exactly another card's grades `Match.OtherWord` (`CatalogAnswerGrader`),
and two concepts one language writes alike are a merge, answered by every concept the prompt stands for (`../README.md`).

**Ukrainian marks its stress**, which a reader cannot guess:
U+0301 after the stressed vowel on `text`, `teaches` and tagged `forms`, leaving `accepts` bare.
One-syllable words and words no dictionary confidently stresses stay unmarked, and a phrase is marked once every word in it is known.
Grading and audio lookup ignore the mark.

**Realizations and notes write the typewriter apostrophe** (U+0027); U+02BC belongs only in `alphabet/`
(`CatalogLintTest.contentWritesTheTypewriterApostrophe`).

## How a grammar rule gets taught

**A rule gets one home, and phrases that exercise it.**
A class fact sits on the earliest card that shows it, a lexical fact on its word;
the phrases are the teaching.

**Write the note in the language it explains**, example-first, from words the card's learner already holds
(`../../scripts/notes-vocabulary.py` checks both directions).
Pick example and phrase carrier words that are already known (or common), short, and natural collocations that illustrate a real use or contrast.
Key a note to a reader's language only for a card that arrives before the learner can read the target,
or a quirk that exists only because these two languages met.

**Keep a note only if it changes what the learner would say or do**, about its own word alone.
Which prefix a word takes is carried by the dashed stem and its `teaches` (`../README.md`);
where the rule is what the learner practices, a phrase that exercises it beats any wording of it.
Never claim a Swahili word is invariable from N-class examples alone (where concord is zero);
check at least two noun classes, and omit "does not change" notes that change nothing a learner would say.

**A contrast pair is two phrases whose difference IS the lesson**,
on a concept the other targets also draw a line through, so it is worth a slot in more than one language.

**A phrase picks its person on purpose**: where the person is free, take the least-represented one.

**Check an authoring pass against the lint**: `CatalogCollisionLintTest` owns the collision rules,
`./gradlew :kern:jvmTest --tests '*Catalog*LintTest*'` is the quick check, `./gradlew :kern:jvmTest` the gate.

## Which area a concept lives in

**An area holds a few dozen cards**, a set a learner can hold in mind and pull forward;
one past `CatalogLintTest.noAreaGrowsIntoADrawer` is cut along the seam a learner would name, which no schedule notices since slugs carry no area.

**A front-group slot is earned by first-day use**, since group order in `areas.json` is card order:
a fixed formula exchanged with a person belongs in `start`, a word to compose sentences from in `compose`.

**Every area's name states a test for belonging that can say no** — a room, an errand, a kind of word, a kind of sentence machinery —
since a name without one becomes the leftover bin; a word that fits no area marks a missing area.

**A core verb is one a beginner needs first:**
impossible to mime, needed daily, and a gain in fluency for a learner who knows a few dozen words.
Every other verb lives with its topic.

**The area is the folder**: `components` resolve inside it, and it is the unit a contributor writes and reviews.
`components` is an unlock gate, so a phrase travels with its component, dropping one that would stay behind.
`../../scripts/catalog-move.py` carries a move and refuses one that would part a phrase from a component.

## What comes early

**A word comes early when a learner who lacks it cannot get around the gap, and late when pointing, miming or a paraphrase in known words does the job.**
Pointing fails on the phone, for absent things and for what the other person says, so a pointable word comes later, not last.
Describing words — colors, size, shape, material, "this one", "thing" — come early, since they carry the paraphrase that finds a missing name.
Urgency (toilet, pain, help) overrides pointability; a frequency list is only a cross-check, blind to urgency.
A group gathers the areas that serve one learning purpose, so a learner's need maps onto whole groups and an order moves whole groups.

## Sources

Starting points for research on what earns a card and what comes early; the two marked *unchecked* need the original before a decision rests on their numbers.
Beginner word lists and their licenses: the workspace's `data/reference/core-vocabulary/`.

- Basic English (Ogden 1930): of 850 words, only 200 picturable things are left to pointing.
- Natural Semantic Metalanguage (Wierzbicka, Goddard): about 65 primes, none a pointable noun.
- Communication strategies (Tarone 1977; Dörnyei 1995): circumlocution names a thing by color, size, shape, material, function and place.
- Defining vocabularies (Longman, about 2000 words; *unchecked*).
- Frequency lists (GSL 1953, NGSL 2013; *unchecked*): their top is function words and light verbs.
- Concreteness (de Groot & Keijzer 2000): concrete words are learned faster, so a late area of pointable things is cheap.
