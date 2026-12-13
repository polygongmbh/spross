# Catalog backlog
Open catalog work, one pointered bullet each, filed by who moves it next: the owner, a decision (ends in its question), ready for any session, or a native speaker; never a gap a script lists (`scripts/audio/coverage.py --missing`, `voices.is_squashed`).
Neighbors: app and code issues `../docs/backlog.md`.

## Needs the owner

- Download Mozilla Common Voice Swahili (CC0, only from Mozilla Data Collective since 2025-10, behind an account and its terms) and unpack it under `data/reference/` (external workspace):
  the one source left for sw phrases and for re-voicing the squashed takes.

## Needs a decision

- 58/212 phrases (27%) carry no `components`: 20 are greetings, component-free by design
  (`catalog/README.md:133-135`), 9 gained theirs in 2db13420, and ~29 (`im-tired`, `wash-your-hands`,
  `i-love-you`, …) have no same-area word to gate on — author the missing word in eight languages,
  move the phrase via `scripts/catalog-move.py`, or declare it a building block?
- es has no `morning`, `afternoon` or `late` and uk no `afternoon` because `mañana` and `tarde`
  already realize `time/tomorrow` and `time/evening` (uk simply has no plain noun for the
  afternoon), one form for two cards inside one area being the collision the lint calls
  unfixable at runtime, so Spanish meets the morning only as `de la mañana` in
  `time/nine-am-sharp` — accept the gap, allow one form on two cards in one area (a lint
  change), or move one of each pair to another area?
- Italian dates: the dayMonth reveal teaches `il otto`/`il undici marzo` on 2 of 31 days
  because a static pattern cannot elide, though the elided `l'{day} {month}` already grades as
  a variant (`catalog/dates/it.json`) — elision-aware date patterns in the engine, or wait for
  an Italian native's ruling on `il otto` vs `l'otto` and the weekday article
  (`lunedì 3 marzo` against `il lunedì 3 marzo`)?
- `CountryAtlas.notes` parses and reaches no screen, the shape the dates calendar just
  answered with a calendar-level `dateNotes` band (`catalog/dates/README.md`) — render the
  atlas' on its reference row, drop the field, or give the atlas page its own prose band?
- `life-death` ships 5 concepts and `people/to-be-born` is the obvious sixth, but moving it
  thins `people`'s family block — does this stay a watch note, or go until a seventh candidate
  (`funeral`? `grave`? `to-grow-up`?) turns up?
- `rufen` → sw `kuita` has no card: en/es/fr/it say one word for calling and phoning (to call,
  llamar, appeler, chiamare — all already `desk/to-call`), so a second card would author one
  meaning twice (`CatalogLintTest.noConceptPairCollidesInTwoLanguages`); `desk/to-call` would
  have to be re-cut to phone/telefonear/téléphoner/telefonare first.
- `shopping/to-deliver` liefern ↔ sw `kupeleka` mirrors hinbringen (take somebody or something
  somewhere), not liefern; an honest re-cut touches all eight languages.
- sw `verbs/to-send` lost the `kutuma`/`kupeleka` contrast when its German note was cut, and it
  stays lost: `kupeleka` is `shopping/to-deliver`'s own card, so naming it here would break "a note
  explains its own word and no other". The pair wants a contrast card if it wants anything.
- The catalog-wide gap sweep reaches only plain digraphs, so two gaps stay one word deep:
  Ukrainian gains nothing (33 of its 35 rows are `letter` rows asked by spoken name, and it
  authors no digraph to sweep), and every position-bound row (de `ch`×3, `s`×2, the
  final-devoicing trio, `er`; es `c`, `g`, `gu`, `r`, `d`) rides its one authored example
  because `context` is prose keyed by the reader rather than a rule the engine can test — a
  machine-readable environment field would open both.
- Ukrainian stress is marked on card texts (`areas/README.md`) but not yet on the alphabet sheet's
  example words, the phrase frames, the clock readings or the calendar and country names.
- Ordinal phrase frames ("Ich bin auf dem vierten Platz") wait on a numeral-side agreement
  field in every language, since the frame must decline the NUMERAL while the general device
  runs the other way (`PhraseTemplate.CountForms` inflects the noun from the numeral) and
  `swahiliNounClass` prefixes a cardinal stem where an ordinal's `-a` concord belongs to the
  frame — ordinals are drilled bare meanwhile, and Swahili cannot
  drill them at all.
- Swahili noun class is a frame-only fact (`swahiliNounClass` names it per phrase frame) while
  the nouns carry no class the way de/fr/es nouns carry `grammar.article`; a catalog
  `"grammar": { "class": "KI_VI" }` on `catalog/areas/*/sw.json` would let an author state it
  once for the frames, the card itself and a future concord drill.
- `leather` has no card though the plan's material set wants it (`docs/plans/learning-goals.md` § Order by circumscribability): sw `ngozi` and uk `шкіра` are also `body/skin`, one pair colliding in two languages (`CatalogCollisionLintTest.noConceptPairCollidesInTwoLanguages`) — author it without sw and uk, or leave the materials at `qualities/wood`, `metal` and `plastic`?
- "This one" has no card because `questions/this` already teaches the demonstrative (das hier, esto, ceci, questo, це), and "the red one" is grammar rather than a word — does a `colors` phrase like `the-red-one` (das rote, el rojo, le rouge, quello rosso) earn the slot by teaching the adjective standing for its noun?

## Ready

- Culture-bound concepts carry a loan only in their own language: audit the rest like `eating/ugali` (sw + de Maisbrei only) and `food/cassava` (sw, en, es, fr only) — every other language gets a native word or no realization, never a transliteration that teaches nothing.
- sw class agreement is only partly tagged: the `-zuri`-style stems still list their agreement forms as untagged `teaches`, and `wa`/`ya` agreements (`wa kutosha`, `wa pili`) stay `accepts` — tag them with their class (`forms`, `catalog/README.md`) for future agreement-built phrases.
- uk `the-exam-is-already-corrected` is built on `перевірити` (check) while the `to-correct`
  component it unlocks from is `виправляти` (fix errors) — phrase and gate name different verbs.
- fr nouns whose plural is not a plain + s carry no plural mark — `celebrations/gift` (cadeaux), `personal-details/zip-code` (codes postaux), `shopping/mall` (centres commerciaux), `grammar/case` and `qualities/wood` (no `=`) — so the card cannot be read as "no plural shown means + s" (`rules/fr.json`).
- Plural marks the rules sheets' check found missing: it `doctor/doctor` (medici) and `transport/tire` (pneumatici) carry no `forms.pl`; fr `admin/office-hours` and `working-hours` (`les horaires`) and en `clothes/underpants` and `market/scales` carry no `plural "only"`; en consonant + y nouns (`living/story`, `place/country`, `organs/artery`, `personal-details/nationality`, `admin/authority`, `emotions/worry`) carry no `forms.pl`; sw `sounds/radio` (`redio`) carries no `plural "="`.
- uk leaves the `meeting-is-at` clock frame unrealized until a `зустріч` card exists for `PhraseVocabAuditTests`.
- Alphabet hints and contexts carry de+en only (`catalog/alphabet/*.json`), so a sw- or
  uk-reading learner — both already selectable as source — meets unhinted rows, and each
  needs its own hint pass rather than a translation of the English: the German pivot prose
  for de is parked in the drafts' notes, while sw needs authoring from scratch (sw `j` is /ɟ/,
  so the en "y in yes" anchor is wrong).
- Swahili concord is taught by note, not exposure: 26 stem entries (`text` opening with `-`)
  across `colors`, `degree`, `desk`, `illness`, `market`, `qualities`, `questions` and `time`
  carry the rule in different wordings and 11 carry nothing, so turning them into phrases the
  way `colors/a-white-car` does (a `concepts.json` entry with emoji and `components` plus a
  realization in all eight language files) is a content project.
- An invariability claim proves nothing when every example is N-class, where the concord is
  phonologically zero: `tupu` and `kavu` both read as invariable that way and both agree
  (`kiti kitupu`, `mkate mkavu`), so both are now dashed stems. Any future note asserting a
  Swahili word does not change needs examples from two classes at least — and mostly should
  not exist, since "this word does not change" is not something a learner would say differently for.
- `scripts/notes-vocabulary.py` still flags ~170 notes in areas 13+ on a later word and ~50 on a grammar term;
  that is the floor after a conservative pass (own-word forms, the contrast word a note exists for, transparent `plural`), so only a new flag wants work.
- `mos` ranks voices the way the ear does but strays per file (`../docs/audio-verdicts.tsv`: Natschoba's "der Finger", heard meh, scores 3.22; joni's "es", heard clean, 1.67), so its floors refuse only the clearly bad until the dataset grows.

## Waits on a native speaker

- Swahili has no realization of `qualities/flat`, `possible`, `allowed` or `comparison/wrong`, whose candidates (`-a bapa` or `tambarare`, `inawezekana`, `inaruhusiwa`, `si sahihi`) neither kaikki nor Tatoeba attests as the plain adjective, and `qualities/round` and `square` read `ya mviringo` and `ya mraba` on the same evidence — a speaker confirms or supplies each.
- The rules sheets' open questions (`catalog/rules/*.json`):
  is each subtitle's "at a glance" idiomatic — sw `kwa mtazamo mmoja` (also on de's sw subtitle), uk `з першого погляду` (reads as "at first sight"; also on de's uk subtitle), it `in un colpo d'occhio` (Treccani lists only `a colpo d'occhio`), eo `per unu rigardo` (Zamenhof's `per unu ekrigardo`)?
  it: is word-initial z mostly [dz] in today's standard, so that "z = ts, sometimes dz" runs backwards, and is `transport/tire` `il` or `lo pneumatico`?
  uk: should the -ння/-тя neuters stand beside "-а/-я feminine" as the exception the cards lean on?
  es: does ll/y = "y as in yes" want a Río de la Plata hedge, and is "plural only" right for vacaciones, deberes, auriculares?
  fr: do "é = ay as in say, but short" and "les amis = lay-zah-mee" read right to an American ear?
  de: are the sw and uk glosses (verb names, `kwa sababu`, `matamshi`, `тому що`, `вимова`, Hand = «гант») right, and does German prose with embedded sw/uk read for those learners?
- 20 Ukrainian words stay unstressed on 25 cards, mostly standard doublets (за́вжди/завжди́, до́говір/догові́р) and unlisted loans (імейл, угалі), plus north and midnight both read пі́вніч: pick one stress each (`data/review/2026-10-09-uk-stress-open.tsv`, external workspace).
- The es review queue — 20 lowest-confidence picks (`admin/office`, `work/leave`,
  `kitchen/reheat`, `bedroom/cuddle` lead it), ~24 medium flags, 49 per-area disputes, the
  author's choice standing in the JSON in every case — waits on a native es-ES speaker
  (`data/orchestration/audio-langs-2026-07/es-content/final/REPORT.md` §5 A first, external workspace, then the
  seven `drafts/*-notes.md` "Review disputes"),
  while five cross-cutting rulings stay with the catalog owner (REPORT §5 C: C2 `desk/internet`
  ships without `article`, C3 cross-gender synonyms under the wrong article tint, C6 `accepts`
  as a demotion bucket, C7 Tatoeba-verbatim strings, C8 cross-area accept-set overlaps) — rule
  on each, or delegate them to the native reviewer with the disputes?
- 38 open questions on `catalog/alphabet/{uk,de,es}.json` wait on a native sweep — 12 uk («йот»
  vs «ий», the в allophony and о raising wording, the ч/щ anchors, ґудзик as `exampleText`),
  11 de (s→/z/ and -ig as the variety anchor, the English respellings, the ẞ policy, the
  Vau/We/Jot/Zett/Eszett strings against the de-DE voice), 15 es (the ll/y merger, which jota,
  the vanishing final d, /s/ in the after-l-n-s trill rule, 2026 letter names), each written up
  in `data/orchestration/audio-langs-2026-07/alphabet-drafts/*-notes.md` (external workspace), the es file teaching
  es-ES throughout so an es-MX voice contradicts the c/z rows out loud (every LatAm divergence
  is in `es-notes.md`), and the 33 uk letter clips (`catalog/audio/uk/manifest.json` `letters`,
  incl. ʼ) never heard against the names the file speaks, where a clip that says something else
  changes the `name` FIELD, never the audio (no lint pins a letter clip to its name by design,
  `CatalogAudioProvenanceTest.audioEntryFieldsAreWellFormed`) — and es's two scope calls are the owner's: do the en-only
  vowel rows i/e/u (Q13) stay, and does a written-accent row (Q14) belong in an alphabet file?
- A Swahili speaker's vocabulary queue: `comparison/neutral`, `aggressive`, `defensive` and
  `organs/thyroid`, `nerve`, `vein` have no honest sw word (absent from `comparison/sw.json`,
  `organs/sw.json`; checked 2026-09-02 against kaikki, freedict, the ipa-dict wordlist and
  Tatoeba — `wastani` is the arithmetic average, `-kali` is already `sharp`, `-jeuri`/`-korofi`
  mean rude, defensive exists only as the verbs `kulinda`/`kujihami`, `tezi` is any gland, and
  `neva`/`vena`/`mshipa` cannot take both nerve and vein in one area), and `organs/intestine`
  sw `utumbo` pl. `matumbo` collides with `body/stomach` `tumbo` pl. `matumbo` (kaikki calls
  `utumbo` class XI with plural `tumbo`).
- A Swahili speaker's forms queue: `catalog/phrases/sw.json:47-60` repeat/write-the-year are
  byte-identical to repeat/write-please and need a heading word (mwaka or tarehe before a bare
  cardinal, as uk cut to `… дату: {slot}`); `time/sw.json:91` `saa tatu asubuhi kamili` (does
  `kamili` follow the day part?) and :38 `mchana` over `alasiri` for early afternoon, with
  `en.json:44` teaching the meridiem where the other four teach the day part; and the weekday
  `abbr` Jtt/Jnn/Jtn/Alh/Ijm/Jmo/Jpl (`catalog/dates/sw.json:17-23`, modeled on it.json) may
  want other truncations.
- A Swahili or Ukrainian native's atlas check: the country atlas ships exonyms and
  nationalities a native has never read (`catalog/countries/*.json`,
  `catalog/language-names/*.json`), authored from sw/uk Wikipedia, Wiktionary and SUM-11 with
  corpus checks, and the residue — which of two attested Swahili stems is canonical, which
  Ukrainian feminines exist at all — is listed with its evidence in the bodies of the two
  `feat(catalog): the atlas reaches …` commits.
- A native speaker per language confirms the 9 idiom pairings in `catalog/areas/idioms/`, whose
  meaning-equivalence judgment is unrecoverable from the JSON;
  uk carries 3 of 9 (сьоме небо, як з відра, тримати
  кулаки) and sw 0, and filling them needs a speaker finding real equivalents, not a
  translation pass.
- A Ukrainian speaker's wording queue, two `bath` cards: `to-put-on-makeup` (de `sich schminken`)
  reads `фарбува́тися`, which also means dyeing one's hair — is `роби́ти макія́ж` (wörtlich
  Make-up machen, now only accepted) the better text? And `im-taking-a-quick-shower`
  (de `Ich gehe kurz duschen.`) reads `Я йду швиде́нько в душ.` (wörtlich ich gehe schnell in
  die Dusche), which sounds stiff — would `Я швиде́нько схожу́ в душ.` (ich geh schnell mal in
  die Dusche) or `Я піду́ швиде́нько в душ.` (ich werde schnell in die Dusche gehen) say it?
- Swahili `connectors/that-conj` *kwamba* needs a check, flagged by the owner while listening: the word and its gloss.
