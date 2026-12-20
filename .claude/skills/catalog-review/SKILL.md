---
name: catalog-review
description: Review one catalog card, or a handful, across all eight languages and settle on wording that mirrors and reads naturally. Use when the owner remarks on a card's wording, a translation "doesn't match" or reads too long, formal or off, an accept or form looks wrong, or a new phrase card goes into all eight languages.
---

# Review a card across its languages

The rules live in their homes; this skill is the order to apply them in.
- `catalog/areas/README.md` § How a realization is worded:
  mirroring, the majority baseline, one poster line, the word a speaker says, register pairs, American English, teaches against accepts; idioms trade mirroring for meaning.
- `catalog/areas/README.md` § What earns a card and § How a grammar rule gets taught: a phrase teaches more than its words, what a note may say.
- `catalog/README.md` § Realization fields: what `text`, `teaches`, `accepts`, `forms`, `orders`, `grammar` and `notes` hold;
  § Homonyms & merges with `SharedForms` (kern): a second meaning comes from a form two cards share.
- `docs/orchestration.md` § Verification agents: how a doubtful word gets checked.

## 1. Lay the card out

Every language side by side, with the concept, its components and which texts ship a recording:

```sh
python3 - SLUG... <<'EOF'
import glob, json, os, sys
for slug in sys.argv[1:]:
    for concepts in glob.glob('catalog/areas/*/concepts.json'):
        area = os.path.dirname(concepts)
        for concept in json.load(open(concepts)):
            if concept['slug'] != slug: continue
            print(area, concept)
            for path in sorted(glob.glob(area + '/??.json')):
                lang = os.path.basename(path)[:2]
                card = json.load(open(path))['words'].get(slug)
                audio = json.load(open(f'catalog/audio/{lang}/manifest.json'))
                spoken = set(audio.get('words', {})) | {a.get('word') for a in audio.get('articles', {}).values()}
                print(f'  {lang}', card, '[rec]' if card and card['text'] in spoken else '')
EOF
```

Every file joins every pair, so each `text` is both a prompt someone reads and an answer someone types.

## 2. Weigh whether the card earns its place

Before any wording, test the card against the fluency frame (`CLAUDE.md` intro, `README.md` § What sets it apart, `catalog/areas/README.md` § What earns a card):
does it let a speaker say something they would not easily pick up from natives,
and does it carry over to everyday situations, ideally several?
Plain `Es klingelt.` beats `Es klingelt an der Tür.`: it covers the phone too.
A card that fails gets a proposal to widen, merge or drop it (a move back or a deletion is the owner's call) instead of a rewording.

## 3. Read each rendering back

Render every `text` word for word into the owner's reference language (de unless the remark names another) and name its device:
an impersonal "they ring", an agentless "the bell rings", a particle, a tense, a conditional.
Flag the drift against the concept: longer, more formal, another construction, an element lost (the door) or added (someone, maybe, the TV).
A rendering whose readback says something else is wrong however idiomatic:
"You're not tired, are you?" reads back as *doch nicht*, where the card says *etwa*.
Read each alternate against its field too:
a number or gender form is a `form`, a different everyday word is `teaches`,
and another concept's word belongs on that concept, whose shared form already answers it.

## 4. Pick the common core

The shortest everyday sentence most languages say the same way sets the core.
Each language renders the core literally where its grammar allows, and with its own device for the same function where not;
where none exists, a note carries the gap.
Correct alternatives, the replaced text among them, go to `accepts`;
the shown text is the core alone, never a correct-but-different sentence.

## 5. Check doubtful words

The content workspace's dictionaries first (`../data/reference/README.md`: kaikki, FreeDict, Tatoeba, ReVo),
then a Sonnet agent with web access where they are inconclusive.
Mark what stays unverified in the table rather than guessing.

## 6. Propose, then apply

Present one row per language: current → proposed, its readback, the alternates it moves;
then a recommendation with its reason.
After the owner's go:
- Edit the area files, then `scripts/catalog-format.py --fix` (only once every agent is done; an agent writes through its `formatted()`),
  and `scripts/notes-vocabulary.py --lang <lang>` where a note changed.
- Gate on `./gradlew :kern:jvmTest`; `--tests '*Catalog*LintTest*'` is the quick check in between.
- Recordings follow the forms: a form still on some card keeps its recording (`accepts` count),
  one no card shows fails `CatalogAudioLintTest` and leaves through `scripts/audio/catalog.py --remove <lang> words <form>`,
  and a new word form is filled with `scripts/audio/catalog.py --fill --lang <lang>`, then `scripts/audio/coverage.py --check`.
  New takes reach the owner as one `scripts/audio/listen.py <lang>:<slug> …` line to run in their terminal.
- The slug stays, even when the wording drifts from it: a rename orphans every schedule (`scripts/catalog-rename-slugs.py`, on request only).
- One commit per settled card or batch, `fix(catalog)` or `enhance(catalog)`, its body naming each language's readback and what stays accepted.
