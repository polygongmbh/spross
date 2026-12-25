# Release — cutting a version and its changelog
How a release is cut, how its number is picked, what earns a changelog entry and how it is worded, and the App Store's "What's New".
Neighbors: what the tag sets off and how builds reach phones `distribution.md`.

## Cutting a release

```sh
# CHANGELOG.md: what moved for the LEARNER, under '## Unreleased'
scripts/release.sh 5.7.2             # heading, version, gates, commit, tag, push, then the app on your iPhone
xdevice --release --all              # every other device of yours ($APPLE_DEVICES)
```

The script owns the mechanical half (`--help`);
two things stay yours: which number, and what the entries say.
The tag's run submits the release for App Review by itself (`docs/distribution.md`).

Recordings are swept once per minor, before its cut, when enough texts changed:
one pass sources every new, changed or flagged take (`catalog/audio/README.md`), and the minor's tag uploads the changed packs.
Between sweeps new texts play the device voice, and flagged takes wait in `catalog/backlog.md`.

These rules follow the shared guidelines' `release-notes.md`, in the learner's words.

## Version numbers

- A major breaks with what came before for good:
  a storage format that cannot be read back, a platform version left behind, a new way the app reaches the learner;
  or a release that reshapes much of what the learner meets at once, such as new ways to answer, a regrouped orchard and a new game together.
- A minor adds something the learner can newly do or learn: a new area, mini-game, screen or mode;
  a major feature also earns a `FeatureHighlight` with its `since` version in `kern` (`FeatureTour`) so returning learners see it once after updating.
- A patch refines what was there, however many learners meet it,
  and a feature reached from one button in a corner is one.
- A version is major.minor, plus the patch only where it is not zero: 10.1, 10.1.2, 10.0.1, never 10.1.0.

## Changelog

`CHANGELOG.md` lists what the learner can newly do or learn, newest first.
An entry lands under `## Unreleased` with the work it describes;
`release.sh` renames that heading to `## VERSION — YYYY-MM-DD` and refuses an empty one.

- A version with three or more substantial bullets opens with a `Summary:` and a `Zusammenfassung:` line: the version in one sentence, in the learner's words.
- An entry names something new: a mode, a mini-game, a screen, an area, a batch of new words.
  A refinement of what was there stays in its commit message —
  a single card added or corrected, a recording, wording, layout, look, a setting, a tolerance, a fallback, a polish.
  A fix gets a line only where the learner saw something break, such as a crash or lost progress.
  A release where nothing clears this bar gets one short line per screen the learner sees changed,
  and one with a single entry adds a second for its refinements, naming what they touch ("Refinements to the memory cards.").
- Tooling, CI and docs never appear.
- One piece of work is one bullet, however many commits it took.
- A bullet is one plain sentence about what the learner sees and hears, in their words:
  no pipeline terms (ship, take, prompt, verdict), no bold lead, no explanation clause;
  an entry for one platform opens with "On iPhone," or "On Android,".
- Right before the cut, `## Unreleased` is reviewed once: prune and merge, reword for the learner,
  then order the bullets from what most learners meet to what fewest do.
- Strike every line a learner would not miss; when the owner strikes one, sharpen this rule.

## The App Store's "What's New"

`marketing/whats-new.md` holds the next release's text, rewritten at each cut, which `release.sh` checks,
and lands in one commit with the changelog's review, right before the cut;
the tag's run fills it into App Store Connect, one `## <locale>` section per store language.
It is a few short bullets, each on its own line starting with "• ",
one per new thing the version brings, each drawn from one or more changelog entries;
refinements never get a bullet of their own, at most one compressed closing bullet such as "• Smaller touches to reminders and the trees.".
