---
name: catalog-cards
description: Add, review, split, move or merge catalog cards and reorganize areas. Use when the owner or a learner suggests a word or phrase, asks whether it deserves its own card, remarks on a card's translation, wording, accepts or forms, or proposes moving cards between areas or splitting an area.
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
                spoken = {form.lower() for form in audio.get('words', {})} | {form.lower().split(' ', 1)[-1] for form in audio.get('articles', {})}
                print(f'  {lang}', card, '[rec]' if card and card['text'].lower() in spoken else '')
EOF
```

## 2. Weigh whether the card earns its place

Before any wording, test the card against § What earns a card.
When moving cards between areas or splitting an area, check every moved card against `catalog/areas/README.md` § What comes early (pointability, circumlocution, urgency) before proposing destinations.
Lay it beside the cards that share its words (same area, compounds, phrases built on it): it must teach something they don't.
Weigh a word sense by sense, by majority: a sense most languages have a separate word for is its own card,
one most say alike widens the existing card.
A card that fails gets a proposal to widen, merge or drop it (a move back or a deletion is the owner's call) instead of a rewording.

For a reviewed card as for a new one, propose the missing relatives that earn a card themselves:
its opposite (a pair goes into `catalog/opposites/pairs.json`), the words beside it in the same scene, the phrase it is mostly said in.

## 3. Read each rendering back

Render every `text` word for word into the owner's reference language (de unless the remark names another), name its device,
and flag its drift from the concept: a rendering whose readback says something else is wrong however idiomatic.
Where the text is another card's word, a dictionary has to list this meaning for it; an approximation leaves the language out (`catalog/README.md`).
Read each alternate against its field (§ How a realization is worded) and against every other language's `text`, since it joins every pair:
one that fits only some of them is dropped, or marks a sense to split off.
The shown text is the majority's common core alone.

## 4. Check doubtful words

The content workspace's dictionaries first (`../data/reference/README.md`: kaikki, FreeDict, Tatoeba, ReVo, Madan for sw),
then a Sonnet agent with web access where they are inconclusive.
Name what stays unverified in the commit message body, its one home: native users report as they come on.

## 5. Propose, then apply

Present one row per language: current (or new) → proposed, its readback, the alternates it moves;
a new card also names its area, its place in the order, and its picture or none;
then a recommendation with its reason.
After the owner's go:
- Edit the area files, then `scripts/catalog-format.py --fix` (only once every agent is done; an agent writes through its `formatted()`),
  and `scripts/notes-vocabulary.py --lang <lang>` where a note changed.
- Gate on `./gradlew :kern:jvmTest`; `--tests '*Catalog*LintTest*'` is the quick check in between.
- Recordings follow the forms: a form still on some card keeps its recording (`accepts` count),
  one no card shows fails `CatalogAudioLintTest` and leaves through `scripts/audio/catalog.py --remove <lang> words <form>`,
  and a new form is fetched and filled per `catalog/audio/README.md`, then `scripts/audio/coverage.py --check`.
  The owner hears only the outliers among the new takes (`catalog/audio/README.md`).
- The slug stays, since a rename orphans every schedule (`scripts/catalog-rename-slugs.py`, on request only).
- One commit per settled card or batch, `feat(catalog)` for new cards, else `fix(catalog)` or `enhance(catalog)`, its body naming each language's readback and what stays accepted.
