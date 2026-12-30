# Rules sheets
The per-language sheet of rules that hold for every card ("French at a Glance"): its file shape, the inline markup, reader fallback, topics, lint and the poster it feeds.
Neighbors: the letter sheets `../alphabet/README.md`, a rule for one word as a note `../areas/README.md`, the screens and the reveal link `../../docs/design.md`.

One file per learned language, `rules/<lang>.json`;
**file presence is the registry**, as for `alphabet/`, and a file for an undeclared language is never read.
The apps show it from a card on Home, a button in the Box's bar and the reveal's plural line (`../../docs/design.md`).

```json
{ "sections": [
  { "id": "plural", "topics": ["plural", "plural-invariable", "plural-only"],
    "title": { "de": "Plural: meist + s — und stumm", "en": "Plural: mostly + s — and silent" },
    "poster": { "col": 1 },
    "blocks": [
      { "kind": "text", "text": { "de": "{m:le} maskulin, {f:la} feminin", "en": "{m:le} masculine, {f:la} feminine" } },
      { "kind": "bullets", "items": [ { "de": "…", "en": "…" } ] },
      { "kind": "table", "rows": [ [ { "de": "Regel: **+ s**", "en": "Rule: **+ s**" }, "la tasse → les tasse**s**" ] ] } ] } ] }
```

- A section has an `id` (slug charset; what a link opens), a `title` and at least one block.
- Blocks are `text`, `bullets` and `table` (rows of cells, an optional `header`):
  structure both phones and the poster lay out in their own way.
  Free markdown or HTML per sheet is ruled out: a phone cannot lay out poster HTML, and every renderer would grow its own subset.
  A verb's persons are a two-column table under a title naming the verb.
- **A wording is a string or an object.**
  A string is written in the learned language and stored once (an example, a verb form);
  an object is keyed by the READER's language (⊆ declared, like `hints` and `notes`).
- **Reader coverage degrades, never breaks**:
  the reader's wording, else the learned language's own, else English;
  a row, item, block or section with none of them is left out (`RulesSheet.read`).
- **Markup** is `**bold**` and the article chips `{m:le}`, `{f:la}`, `{n:das}`, parsed once in kern into spans;
  a chip wears its gender's hue and reads by its label alone.
  Anything else is text; a stray `{`, `}` or an unclosed `**` fails the load.
- **Topics** are a closed set kern owns (`RulesTopic`): `plural`, `plural-invariable`, `plural-only`, `noun-class`, `genus-marker`, `elision`,
  each raised by the reveal's plural line (a form, `=`, `only`, a Swahili noun's class, which goes first)
  or an elided article's gender chip;
  a topic stands on at most one section, and a sheet without it shows no link.
- `poster` (on the root, a section or a block) is the poster's layout hint, an object the apps ignore:
  the page's `subtitle`, a section's `col`umn and `hint` for the tinted box, a table's `first` column width.
  The sheet is the poster's source (`sprachposter`'s `tools/generate.py`), rather than a copy of the poster's HTML in the app, which would drift at the first corrected rule;
  it keeps to its poster page: the generator prints it on one A4 page, so a line added in one place is a line cut in another.
- Apostrophes are U+0027 and the space before French `? ! : ;` is a plain one, as in the cards;
  the poster sets its own typography.

## What goes in

- Only what holds for every card of the language; a rule for one word is that word's note.
  Hedge a rule with exceptions ("mostly", "almost always") rather than leave it out.
- Examples are plain text, not slugs: they illustrate a rule, and a vocabulary edit never touches a sheet.
- The sheet is whole from day one rather than unlocking with the box: a half-hidden sheet costs more reading than it saves.
- Every reader-keyed wording carries `de` and `en` (`RulesSheetLintTest`); another reader gets the learned language's own wording where it is written, else English.
- A sheet is content: it ships after the same independent verification as catalog words.
