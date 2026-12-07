# Release — cutting a version and its changelog
How a release is cut, how its number is picked, what earns a changelog entry and how it is worded, and the App Store's "What's New".
Neighbors: what the tag sets off and how builds reach phones `distribution.md`.

## Cutting a release

```sh
# CHANGELOG.md: what moved for the LEARNER, under '## Unreleased'
scripts/release.sh 5.7.2             # heading, version, gates, commit, tag, push
xdevice --release --all              # your own devices ($APPLE_DEVICES) — a separate build, from here
```

The script owns the mechanical half (`--help`);
two things stay yours: which number, and what the entries say.
The tag's run submits the release for App Review by itself (`docs/distribution.md`).

These rules follow the shared guidelines' `release-notes.md`, in the learner's words.

## Version numbers

The number is a judgment call; `release.sh` prints commit counts as guidance, a prompt rather than a rule.

- A major breaks with what came before for good:
  a storage format that cannot be read back, a platform version left behind, a new way the app reaches the learner.
- A minor adds something the learner can newly do or learn: a new area, drill, screen or mode.
- A patch refines what was there — fixes, wording, layout, look, recordings — however many learners meet it;
  a feature reached from one button in a corner is a patch, however many `feat:` commits it took.
- Every upload is its own version; a fix after an upload is the next patch.
- The App Store version's name leaves out a zero patch, so 10.0.0 is listed as 10.0;
  the build, the tags and the changelog keep all three numbers.

## Changelog

`CHANGELOG.md` lists what the learner can newly do or learn, newest first.
An entry lands under `## Unreleased` with the work it describes;
`release.sh` renames that heading to `## VERSION — YYYY-MM-DD` and refuses an empty one.

- Each version opens with a `Summary:` and a `Zusammenfassung:` line: the version in one sentence, in the learner's words.
- An entry names something new: a mode, a drill, a screen, an area.
  A refinement of what was there stays in its commit message —
  a card added or corrected, a recording, wording, layout, look, a setting, a tolerance, a fallback, a polish.
  A fix gets a line only where the learner saw something break, such as a crash or lost progress.
  A release where nothing clears this bar gets one short line per screen the learner sees changed.
- Tooling, CI and docs never appear.
- One piece of work is one bullet, however many commits it took.
- A bullet is one plain sentence about what the learner sees and hears, in their words:
  no pipeline terms (ship, take, prompt, verdict), no bold lead, no explanation clause;
  an entry for one platform opens with "On iPhone," or "On Android,".
- Right before the cut, `## Unreleased` is reviewed once: prune and merge, reword for the learner,
  then order the bullets from what most learners meet to what fewest do.
- Strike every line a learner would not miss; when the owner strikes one, sharpen this rule.

## The App Store's "What's New"

`marketing/whats-new.md` holds the next release's text, rewritten at each cut, which `release.sh` checks;
the tag's run fills it into App Store Connect, one `## <locale>` section per store language.
It is a few short bullets, each on its own line starting with "• ",
one per new thing the version brings;
refinements never get a bullet of their own, at most one compressed closing bullet such as "• Smaller touches to reminders and the trees.".
