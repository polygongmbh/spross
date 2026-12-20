# What earns a slot, and where it lives
Whether a concept earns a card, how its realization is worded, which area it belongs to and what comes early, across every language file.
Neighbors: the file format `../README.md`.

## What earns a card

**Every slot has to buy fluency.**
This is the card-level test of the product frame, `../../README.md` § What sets it apart:
a card earns its place when it lets a speaker say something they would not easily pick up from natives,
and carries over to everyday situations, ideally several.
Plain `Es klingelt.` beats `Es klingelt an der Tür.`, because it covers the phone too.
Charm is not a qualification.
Redundancy is the usual symptom:
when two entries serve one situation, keep the one whose words go furthest elsewhere.
Of several phrases with a single word swapped, keep one,
preferring the one that also teaches something small like gender agreement --
unless the SWAP is the lesson (a contrast pair, below).

**A phrase has to teach more than its words.**
A sentence that is only its own vocabulary in a row is already known
the moment those words are, so it buys nothing.
What earns the slot is the small extra the words alone do not give --
an agreement (es `mucha agua`, feminine against `el agua`),
the form a construction forces (uk `чи` in a choice question, not `або`),
an idiomatic turn, or one small function word carried in on the side.

**Prefer splitting a word out of a phrase over inflating the phrase.**
Short phrases keep typing manageable and let the word be recalled on its own,
and `adjective` is the catch-all that takes whatever is neither noun nor verb
(`draußen`, `immer`, `Vorsicht`).
A word too marginal for a card of its own rides in as the bare collocation
with the word it lives with (`bellen` in `Der Hund bellt.`);
a phrase's `components` gate can then only name the side that HAS a card.

**A picture only where it cannot mislead.**
`emoji` is authored wherever an honest picture exists and left off where none does,
because a wrong cue costs more than a missing one.
A loose picture is not a wrong one:
🌀 for the washing machine or 🥧 for the oven stays as a memory anchor.
A picture misleads when it reads as another word
(💯 as a hundred, 🎮 as a game)
or repeats a picture the app or the same area already gives a meaning (🎭 is the idiom badge, 💤 the suspended one).
A phrase takes its topic's picture,
so sharing one with the word it is built from is expected;
two distinct WORDS in one area sharing a picture is not,
unless one names the other (`Zähne putzen` may wear the toothbrush's).

**`depicts` marks a picture that IS the word**, one a player could name without the card:
a concrete thing with an unambiguous picture (🍎 apple, 🐕 dog, 🚲 bicycle),
where the picture alone stands for the word on a memory face with nothing else to read.
A loose anchor, an abstract meaning, a picture that also reads as a neighbor
(🌀 washing machine, ❤️ love, 🐾 animal)
or one a culture would read differently stays untagged;
when in doubt, leave it off, because a picture face that misleads is a match nobody can make.

**A card that has not earned its slot moves back; it is deleted only on request.**
Content is keyed by slug and recordings by the form they speak,
so a move to a later shelf preserves every realization and every recording,
while a rename orphans the schedule (`../README.md`).
`../../scripts/catalog-move.py` carries the move.
Deletion stays available and is the user's call to make.

## How a realization is worded

**A realization mirrors the concept, not the translator's instinct.**
Every word in one language's text should have a visible counterpart in the others' --
that mapping is how a learner works out which word did what.
A language without a literal match uses its own device for the same function,
and its text, read back word for word, still says that function:
`Bist du etwa müde?` is en `by any chance`, es a future of guessing, fr a conditional with `par hasard`, it `mica`, uk `часом`,
while "You're not tired, are you?" reads back as *doch nicht* and teaches another word.
Where a language has no such device either --
a greeting formula, `Feierabend`, the Swahili clock --
a `notes` entry carries the gap.

**The majority sets the baseline, and no language is the fixed point.**
When the languages disagree, lay all eight side by side and ask which way most of them go:
`to-put` is one generic verb in en/fr/es/it/eo/sw, and de `legen`/`stellen` and uk
`класти`/`ставити` are the exceptions -- so the concept stays bare and those two teach both,
rather than every language growing a phrase to suit German.
The same goes for a phrase: pick the shortest everyday wording that is idiomatic AND mirrors in the most
languages, and move the rest toward it (`Hier gibt es kein Internet.` / `There's no internet here.`,
not `Wir haben kein Internet.` against `There's no internet.`).
A verb card stays a verb with at most a qualifying object, never a sentence --
and a card whose text is a phrase never accepts its bare verb.

**A phrase fits one line** -- about 38 characters of German, 42 of the others --
because it is also printed on the posters (`../../../sprachposter/`).
Unlike a poster-only phrase it smuggles in no extra adjective for vocabulary's sake.

**Idioms are the exception.**
An idiom (`kind: "idiom"`, `idioms/`) is figurative by definition,
so faking word-correspondence would teach the wrong idiom.
The curation bar replaces word-mirroring with **meaning-equivalence**:
ship a pairing only where another language has a genuinely equivalent expression,
and use the ordinary coverage rule to omit a language honestly where none is known.
`notes` carries the literal back-translation of each side's imagery:
that gap, made visible on reveal, is the actual teaching content.
Write it as `Wörtlich: <back-translation>.`
(or the reader's own language's word for "literally"),
with no quote marks around the back-translation itself.

**Baked-in objects**: a verb carries its object in EVERY language or in none.
Swahili often cannot go bare because one verb covers several German ones
(`kupanda` = besteigen/einsteigen/pflanzen),
and then the object is authored across the board.
The exception is a **merge**, where the target has one word for two source concepts
and the object is the disambiguator:
carried by the merged language alone, governed by the homonym rule (`../README.md`).
Before reaching for a merge, ask whether the SOURCE concept is under-specified too --
usually it is, and then the object belongs in all eight languages.
Keep the merged language's private object only where the source really is unambiguous
and the others would sound wrong carrying one --
and price the length in: a side over `WidgetSnapshotBuilder.MAX_TEXT_CHARS`
stops reaching the widget.

**An alternate the card TEACHES is knowledge; one it only ACCEPTS is a surface**
(the fields are `../README.md`).
- **An accept stays only while it says what the card means.**
  A replaced wording moves to `accepts` when it still says exactly that, so nobody's typed answer stops grading;
  a narrower or wider sentence leaves, however correct, because accepting it grades the learner on another meaning.
- **A second meaning answers through the text two cards share**:
  another concept's word belongs on that concept, whose shared form already credits both (`SharedForms`, kern),
  so no card accepts it by hand.
- **Spell the alternate out.**
  An abbreviation of a form the card already carries teaches nothing the long form does not,
  so it goes in `accepts` (en `résumé` names *curriculum vitae*, not CV).
  An abbreviation that IS the everyday word goes in `teaches` (es `id-card` DNI).
- **English is authored in American spelling and vocabulary.**
  A SPELLING goes in `accepts` (`color`/`colour`, `gray`/`grey`): accept it, never teach it.
  A different WORD goes in `teaches` (`truck`/`lorry`, `faucet`/`tap`),
  because knowing "truck" does not tell anyone what a lorry is.
  Slugs and prose follow the American form,
  except where the everyday word already names another card (`tin-can`, beside the modal `can`).
- **A register pair is a swap, not a rewrite**:
  the du-form differs from the Sie-form in the address alone.
  Lint holds the politeness particle equal across `text` and every alternate, in both directions.
  Which register `text` carries is the **scene's** call --
  the counter, the surgery and the office say Sie, the kitchen and the hall say du --
  so a phrase whose scene fixes the register carries no register alternate at all,
  and only the phrases that travel between scenes carry both.
- **An inflected form is taught.**
  An agreement or number form is something the learner meets and must recognize,
  so it is a tagged `form`, never an accept (es `blanco` → `"f": "blanca"`).
  The other number stays an accept only where speakers use both interchangeably (es `escalera`/`escaleras`, it `pantaloni`/`pantalone`);
  elsewhere a singular answers no plural entry, since the number is part of what the card teaches.
  A phrase's speaker-gender form is taught once its recording state matches `text`'s,
  and accepted until then.

**Pick the word a speaker says, never the word that sits furthest from another card.**
Two realizations one edit apart are safe by construction:
a typed form that is exactly some card's answer grades `Match.OtherWord`
(`CatalogAnswerGrader`).
Two concepts one language writes alike are a merge, fine in any area (`../README.md`):
every concept the prompt stands for answers it (de `gehen` is to go AND to walk).

**Ukrainian marks its stress**, which writing leaves out and a reader cannot guess:
the combining acute U+0301 directly after the stressed vowel (`пі́вніч`),
on `text`, `teaches` and tagged `forms`, never on `accepts`, which nobody sees.
A one-syllable word goes unmarked, and so does a word no dictionary confidently stresses;
a phrase is marked only once every word in it is known.
Grading drops the mark on both sides, so nobody has to type it;
a recording is filed under the stressed form, so a stress-marked card hears only a take of that reading.

**Realizations and notes write the typewriter apostrophe** (U+0027);
the modifier letter U+02BC belongs only inside `alphabet/`
(`CatalogLintTest.contentWritesTheTypewriterApostrophe`).

## How a grammar rule gets taught

**A rule gets one home, and phrases that exercise it.**
A CLASS fact -- German's two-way prepositions, the accusative most verbs take --
is stated once, on the earliest card that shows it;
a LEXICAL fact -- that `folgen` takes the dative -- sits on that word.
The phrases are the teaching:
a learner who produces `Siehst du mich?` has the accusative.

**Write the note in the language it explains.**
One wording where eight translations would each serve one,
and it is the language the learner is there to read.
Write it example-first:
`мама → мамо, тато → тату` teaches the vocative to somebody who could not yet read the word for it.
The examples have to be words the card's own learner already holds --
`../../scripts/notes-vocabulary.py` names both forward and backward vocabulary issues.
A chain of teaches explains nothing to the learner who is missing the first link.
Key a note to a reader's language only where the shared wording will not do --
a card that arrives before a learner could read the target,
and a quirk that exists only because these two languages met
(Spanish `doler` explained as German's `gefallen`, an idiom's back-translation).

**Keep a note only if it changes what the learner would say or do**;
pure etymology ("wörtl. ...") is cut,
so is a form's invariance -- nobody inflects a word they were never shown inflecting.
Which prefix a word DOES take is carried by the dashed stem and its `teaches` (`../README.md`),
never by a note.
A note explains its own word and no other.
Where the rule is what the learner has to practice,
a phrase that exercises it beats every wording of it.

**A contrast pair is two phrases whose difference IS the lesson.**
`Wir fahren in die Berge.` beside `In den Bergen ist es kalt.`
teaches the case `in` takes for a destination against the one it takes for a location.

**The pair has to be worth a slot in more than one language.**
Pick the concept the other targets also draw a line through.
That mountain pair fires in German (Dativ/Akkusativ),
Esperanto (`en la montaro`/`en la montaron`) and Ukrainian (`у горах`/`в гори`) alike;
the languages that draw no line teach exactly that.

**A phrase picks its person on purpose.**
The corpus leans heavily on 1sg, third-person NPs and `Sie`;
third plural and `ihr` are unattested.
A new phrase whose person is free takes the least-represented one.

**Check an authoring pass against the lint, not against a script you wrote for it.**
`CatalogCollisionLintTest` owns the collision rules;
`./gradlew :kern:jvmTest --tests '*Catalog*LintTest*'` is the authority.
The full gate stays `./gradlew :kern:jvmTest` after a content edit.

## Which area a concept lives in

**An area holds a few dozen cards.**
It is a shelf a learner can hold in their head and choose to pull forward,
not a drawer everything vaguely related falls into --
so an area growing past the line `CatalogLintTest.noAreaGrowsIntoADrawer` holds asks to be cut along the seam a learner would name.
The cut is cheap: the slug carries no area, so nobody's schedule notices.

**A front-group slot is earned by what a learner can use on the first day.**
Introduction walks a flat seed order,
so group order in `areas.json` IS card order --
a shelf placed eleventh is two hundred cards in.
The `start`/`compose` seam states the test:
a fixed formula you exchange with a person belongs in `start`,
a word you compose your own sentences from belongs in `compose`.

**No area may be the leftover bin.**
An area whose name states no test for belonging will refill,
because every word that fits nowhere fits there.
Every area's name must answer *what gets in*,
and the answer must be able to say no:
a room (`kitchen`), an errand (`admin`), a kind of word (`colors`, `qualities`),
a shelf of sentence machinery (`place`),
or the deliberately narrow `core-verbs`, which admits only the verbs a beginner cannot get by without.
A word that fits none of them is evidence that a shelf is missing.

**The core verbs are the ones a beginner cannot get by without.**
A verb earns its place when it passes all three tests:
it cannot be mimed or pointed around, it is needed daily,
and it buys fluency for a learner who knows only a few dozen words --
*to be*, *to have*, *to want*, *to go*, *to give*, *to wait*.
Whether it lacks a better home is no test.
A verb that fails one goes to its topic or leaves the catalog, however common it is:
*to start* and *to finish* are daily but a beginner gets by without them, and *to appear* buys a beginner nothing.
Being a verb is no reason to be here, and a newcomer pushes a less crucial verb out.

The area is the folder, and two things ride on it:
`components` resolve inside it,
and it is the unit a contributor writes and reviews.
A phrase gating on a component travels with it --
`components` is an unlock gate, not a claim about the sentence's words,
so a phrase whose second component would stay behind simply drops it.

Moving is mechanical:
`../../scripts/catalog-move.py` carries every language's realization verbatim,
appends words before the destination's phrase block,
and refuses a move that would part a phrase from a component.

## What comes early

**A word comes early when a learner who lacks it cannot get around the gap, and late when pointing, miming or a paraphrase in known words does the job** (owner, 2026-12-13).
Pointing works only while the thing is in the room, and fails on the phone, for absent things and for everything the other person says,
so a pointable word comes later, not last.
Describing words — colors, size, shape, material, "this one", "thing" — come early on their own account:
they carry the paraphrase that finds a missing name, "the small red round one".
Urgency (toilet, pain, help) is the second key and overrides the first;
a frequency list is only a cross-check, since it cannot see urgency.
A group gathers the areas that serve one learning purpose — people and what they think and feel, meals, getting around, the household —
so a learner's need maps onto whole groups and an order moves whole groups: holidays sit with getting around, celebrations with people.

Sources (figures from secondary summaries; the two marked *unchecked* need the original before a decision rests on their numbers):
- Basic English (Ogden 1930): 850 words, whose 100 operations and 150 qualities are the abstract layer, with only 200 picturable things left to pointing.
- Natural Semantic Metalanguage (Wierzbicka, Goddard): about 65 primes nothing simpler defines — think, know, want, feel, this, more — none a pointable noun.
- Communication strategies (Tarone 1977; Dörnyei 1995, *TESOL Quarterly* 29(1)): circumlocution names a thing by its color, size, shape, material, function and place.
- Defining vocabularies (Longman, about 2000 words; *unchecked*): the layer a dictionary explains every other word with.
- Frequency lists (West's GSL 1953, the NGSL 2013; *unchecked*): their top is function words and light verbs, not nouns for things.
- Concreteness (de Groot & Keijzer 2000, *Language Learning* 50(1)): concrete words are learned faster and kept longer, so a late pointable shelf is cheap when it comes.
