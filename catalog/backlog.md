# Catalog backlog
Open catalog work, one pointered bullet each, filed by who moves it next: the owner, a decision (ends in its question), or ready for any session; never a gap a script lists (`scripts/audio/coverage.py --missing`, `voices.is_squashed`), and never a native check: native users report as they come on, so an unverified word is named in its commit message body alone.
Neighbors: app and code issues `../docs/backlog.md`.

## Needs the owner

- Download Mozilla Common Voice Swahili (CC0, only from Mozilla Data Collective since 2025-10, behind an account and its terms) and unpack it under `data/reference/` (external workspace):
  the one source left for sw phrases and for re-voicing the squashed takes.
- Rule on the five cross-cutting es calls in `data/orchestration/audio-langs-2026-07/es-content/final/REPORT.md` §5 C (external workspace) — C2 `desk/internet` without `article`, C3 cross-gender synonyms under the wrong article tint, C6 `accepts` as a demotion bucket, C7 Tatoeba-verbatim strings, C8 cross-area accept-set overlaps: how does each go?
- es alphabet scope (`data/orchestration/audio-langs-2026-07/alphabet-drafts/es-notes.md` Q13, Q14, external workspace): do the en-only vowel rows i/e/u stay, and does a written-accent row belong in an alphabet file?
- The `audio-ratings` branch (one commit, 2026-12-15) holds the owner's es ratings and drops 27 takes that lose to the device voice — bring it in, sparing any take replaced since?

## Needs a decision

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
- 20 Ukrainian words stay unstressed on 25 cards, mostly standard doublets (за́вжди/завжди́, до́говір/догові́р) and unlisted loans, and north and midnight both read пі́вніч (`data/review/2026-10-09-uk-stress-open.tsv`, external workspace) — which stress does each take?
- 11 Swahili nouns show no class because the sources split or name none (`NounClassLintTest`): `polisi` as the institution (N or M-/WA-), `kiu` (N or KI-/VI-), `kelele` (N or JI-/MA-), `wasifu` (N or U-), `masika` and `vuli` (N or JI-/MA-), `pwani` (N or PA-), `toroli` (N or JI-/MA-, which also doubts its `=`), `kano`, `tezi` and `nyuzi` as degrees —
  and three stated classes want a second look: `hospitali` N beside the plural `mahospitali`, `anga` and `jua` JI-/MA- where N is heard too — which class does each take?

## Ready

- ~29 component-free non-greeting phrases (`im-tired`, `wash-your-hands`, `i-love-you`, …): treat genuine everyday chunks as building blocks,
  and author the missing word or move the phrase via `scripts/catalog-move.py` only where the base word belongs in the curriculum.
- Italian dates: make date patterns elision-aware in kern so dayMonth reveals teach `l'otto` / `l'undici marzo` instead of `il otto` / `il undici marzo` (`catalog/dates/it.json`).
- Drop the unused `CountryAtlas.notes` field (no `catalog/countries/*.json` authors `notes`).
- Culture-bound concepts carry a loan only in their own language: audit the rest like `eating/ugali` (sw + de Maisbrei only) and `food/cassava` (sw, en, es, fr only) — every other language gets a native word or no realization, never a transliteration that teaches nothing.
- sw class agreement is only partly tagged: the `-zuri`-style stems still list their agreement forms as untagged `teaches`, and `wa`/`ya` agreements (`wa kutosha`, `wa pili`) stay `accepts` — tag them with their class (`forms`, `catalog/README.md`) for future agreement-built phrases.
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
