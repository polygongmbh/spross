---
name: catalog-cards
description: Add, review, split or merge catalog cards across all eight languages, with wording that mirrors and reads naturally. Use when the owner suggests a word or phrase for the catalog or passes on a learner's word suggestions, asks whether a word deserves its own card, or remarks on a card — a translation "doesn't match" or reads too long, formal or off, an accept or form looks wrong.
---

# Add or review a card across its languages

The rules live in `catalog/areas/README.md` (what earns a card, how it is worded, what a note may say);
this skill is the order to apply them in.
What each field holds is `catalog/README.md` § Schemas, and how a doubtful word gets checked `docs/orchestration.md` § Verification agents.

## 1. Lay the card out

Every language side by side, with the concept, its components and which texts ship a recording.
A term is a slug or a form in any language, so search a new word by its translations too, one term per sense:
the catalog may already hold it under another name.

```sh
python3 - TERM... <<'EOF'
import glob, json, os, sys
for term in sys.argv[1:]:
    print('#', term)
    for concepts in sorted(glob.glob('catalog/areas/*/concepts.json')):
        area = os.path.dirname(concepts)
        words = {os.path.basename(path)[:2]: json.load(open(path))['words'] for path in sorted(glob.glob(area + '/??.json'))}
        for concept in json.load(open(concepts)):
            slug = concept['slug']
            cards = {lang: held.get(slug) for lang, held in words.items()}
            forms = {form.replace('\u0301', '').lower() for card in cards.values() if card
                     for form in [card['text'], *card.get('teaches', []), *card.get('accepts', [])]}
            if term != slug and term.lower() not in forms: continue
            print(area, concept)
            for lang, card in cards.items():
                audio = json.load(open(f'catalog/audio/{lang}/manifest.json'))
                spoken = set(audio.get('words', {})) | {a.get('word') for a in audio.get('articles', {}).values()}
                print(f'  {lang}', card, '[rec]' if card and card['text'] in spoken else '')
EOF
```

Every file joins every pair, so each `text` is both a prompt someone reads and an answer someone types.

## 2. Weigh whether the card earns its place

Before any wording, test the card against § What earns a card.
Lay it beside the cards that share its words (same area, compounds, phrases built on it): it must teach something they don't.
Weigh a word with several senses sense by sense, and let the majority of the eight languages decide:
where most have a separate word the sense is its own card, though a few say both alike;
where most say both alike, it widens the existing card.
A card that fails gets a proposal to widen, merge or drop it (a move back or a deletion is the owner's call) instead of a rewording.

Then look at its relatives, for a reviewed card as for a new one:
its opposite (a pair goes into `catalog/opposites/pairs.json`), the words beside it in the same scene, and the phrase it is mostly said in.
Propose the missing ones that earn a card themselves.

## 3. Read each rendering back

Render every `text` word for word into the owner's reference language (de unless the remark names another), name its device,
and flag its drift from the concept: a rendering whose readback says something else is wrong however idiomatic.
Where the text is another card's word, a dictionary has to list this meaning for it; an approximation leaves the language out (`catalog/README.md`).
Read each alternate against its field too (§ How a realization is worded, the teaches and accepts list),
and against every other language's `text`, since it is prompted in every pair:
one that fits only some of them is dropped, or marks a sense to split off.

## 4. Pick the common core

The majority baseline sets the core (§ How a realization is worded); the shown text is the core alone.

## 5. Check doubtful words

The content workspace's dictionaries first (`../data/reference/README.md`: kaikki, FreeDict, Tatoeba, ReVo, Madan for sw),
then a Sonnet agent with web access where they are inconclusive.
Name what stays unverified in the commit message body, its one home: native users report as they come on.

## 6. Propose, then apply

Present one row per language: current (or new) → proposed, its readback, the alternates it moves;
a new card also names its area, its place in the order, and its picture or none;
then a recommendation with its reason.
After the owner's go:
- Edit the area files, then `scripts/catalog-format.py --fix` (only once every agent is done; an agent writes through its `formatted()`),
  and `scripts/notes-vocabulary.py --lang <lang>` where a note changed.
- Gate on `./gradlew :kern:jvmTest`; `--tests '*Catalog*LintTest*'` is the quick check in between.
- Recordings follow the forms: a form still on some card keeps its recording (`accepts` count),
  one no card shows fails `CatalogAudioLintTest` and leaves through `scripts/audio/catalog.py --remove <lang> words <form>`,
  and a new word form is filled with `scripts/audio/catalog.py --fill --lang <lang>`, then `scripts/audio/coverage.py --check`.
  New takes reach the owner as one `scripts/audio/listen.py <lang>:<slug> …` line to run in their terminal.
- The slug stays, since a rename orphans every schedule (`scripts/catalog-rename-slugs.py`, on request only).
- One commit per settled card or batch, `feat(catalog)` for new cards, else `fix(catalog)` or `enhance(catalog)`, its body naming each language's readback and what stays accepted.
