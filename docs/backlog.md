# Backlog — session-discovered, out-of-scope issues
Out-of-scope issues, one pointered bullet each, filed by who moves them next: the owner, a decision (ends in its question), ready for any session, or revisit when it grows.
Neighbors: catalog content `../catalog/backlog.md`.

## Needs the owner

- Sync stays hidden on the phones (`SyncProtocol.DEFAULT_BASE_URL` unset) until it has run end to end on two real devices, then gets back its changelog line ("Sync, free during the beta, keeps your progress the same on all your phones once you sign in with your email address."); its live setup: the SMTP account for `/srv/spross-sync/.env` (until then sign-in codes only reach `docker logs spross-sync`),
  the App Store privacy label and Play data-safety form for email address and app activity,
  the exact name and processing agreement of the host the privacy page names (`web/privacy.html`),
  and a DNS record for `sync.spross.net` (`server/deploy/Caddyfile.site`).
- The web app is built but not deployed: look at it locally (`scripts/web-app.sh --help`), deploy with `scripts/web-app.sh --deploy --caddy`,
  open `https://spross-sync.polygon.gmbh/app/` on a phone and a desktop, then link it from `README.md` and the marketing page (`docs/design.md` § The web app).
- Reconcile the `website` branch (`../app-website` worktree, `docs/plans/website.md`) with `main` and decide what of it ships.
- CC BY-SA §2(a)(5)(B) vs FairPlay needs a legal read now that the app is on the App Store (`docs/audio-licensing.md` § 6 item 1: 2094 of 3597 files, mitigation on record);
  items 2–3 there are the es accent and Azure S0.
- Real hardware has to time the assembled dates accepted set, an uncapped cross-product graded on every keystroke (worst de Sprosse 6 ≈ 128 five-word forms per `evaluate`, typical ~16), on the oldest supported phone before it is trusted free (`DateDrillTasks.fill`;
  `NumberReadingIndex.INDEXED_CARDINALS` states the bound precedent).
- Real hardware still has to answer three things about the Android player (`android/.../audio/Pronouncer.kt`):
  how the boost and lead skip sound, one letter-drill run end to end,
  and whether `MODIFY_AUDIO_SETTINGS` is needed for a session-scoped effect.
- Real hardware has never seen watch pairing,
  and complication rendering was never screenshot-verified (no simctl affordance).
- Real hardware has never run placement on either phone: the level rows and counts, the check on the session's card, the area list, the first round,
  the settings row, a new target, and a sync between two devices after lowering a level (`docs/placement.md`).
- Posters for it, eo and en: their rules sheets render, but no `sprachposter` spec places their rooms yet (`catalog/rules/README.md`).
- Real hardware once: on the emulator with a hardware keyboard, Enter after `input text` could walk focus onto the session top-bar mute toggle and flip it, probably an emulator artifact (`android/.../ui/SessionScreen.kt` top bar).

## Needs a decision

- A missed letter-name tile question opens its card although the tiles already mark the answer (`DrillRunProgress.showsAnswer`) —
  keep it closed there, as iOS once did?
- The repo grants nobody anything —
  there is no `LICENSE` file, while `docs/sync.md` plans a paid service around a free and open app;
  the options and what constrains them are `docs/source-license.md`, and the decision is the owner's.
- Watch practice laps repeat one order within each part (unasked, misses, right) until the next snapshot,
  since `fb7668f4` dropped the lap jitter —
  should words of similar standing reorder again, and does kern or Swift decide it?
  (`WatchModel.practiceLap`)
- `tools/FaceGen --seed` reads the retired `vocab-*.json` and a `../../content` that no longer exists —
  port it to the catalog join or delete it.
- Android ships every recording: the APK carries all of `catalog/audio/` (207 MB), and per-language Play asset packs wait on a Play listing (`plans/audio-delivery.md`).
- Compound/morpheme-boundary training for a compounding language (marking the component seams inside a German compound, the way Leichte Sprache's mediopunkt does) is a distinct unbuilt drill needing curated component-boundary data,
  and syllable data would not deliver it since a syllable split cuts through a stem rather than landing on a seam ("Fei-er-tag" buries "Feier") —
  considered for word scramble (`WordScrambleMasking`) and left out.
- The iOS session summary burst has geometry and timing Android does not draw —
  port it through kern `design/`, or keep it an iOS flourish?
  (`App/Sources/Design/SessionSummaryView.swift`)
- Card geometry is still written on both platforms (emoji slot, reveal rule, replay target, verdict tile, card reserves, activity strip gutter) —
  where does native spacing end and a kern `design/` value begin?
- Emoji as chrome or content:
  `Drill.emoji` and `DrillPauseReason.emoji` live in kern while the milestone KDoc calls glyphs chrome and both phones keep their own `AnswerStreakMilestone` glyph table,
  and both widgets and the watch tile write their own 🗂️ stand-in for a card with no picture —
  which side owns a glyph?
- `web/site.js` runs its own numbers ramp beside kern's `NumbersRun` —
  should the site read kern's JS export instead?
- The catalog's groups put Body & Health before Getting Around, so "getting by" reaches organs before transport —
  reorder the groups so it reads as everyday survival, for instance Body & Health after Getting Around with each level still ending at the same group?
  (`catalog/areas.json`, `docs/placement.md` § Levels; suggestions only while the catalog is being refined)
- An `l'` noun shows its gender by the article's hue alone and its headword is tap-to-speak, so nothing on the card links the rules sheet's gender section —
  add an `m.` / `f.` chip beside an `l'` headword, fixing the color-only cue and carrying the link (topics `genus-marker` and `elision` in `RulesTopic`)?
- German's rules sheet has no plural section, so its always-present plural line links nothing —
  add a short one that still fits the de-sw and de-uk poster pages? (`catalog/rules/de.json`)
- Paying for hosted sync (`docs/sync.md` § What it serves): a web checkout serves Android and direct installs,
  while iOS generally needs in-app purchase and its link-out rules moved in 2025 and differ by region, to be checked against the current guidelines before any paywall —
  which rails, and is a one-time supporter purchase priced beside the subscription?
- `web/site.css` and `web/app/src/jsMain/resources/app.css` both restate kern's palette by hand —
  export `Palette` as CSS variables through a facade so kern is their one source?

## Ready


### Apps & tooling
- Before the web app goes public, `web/privacy.html` and the legal page name what stays in the browser, that the box goes to the sync server once signed in,
  and that Chrome's "Google" voices synthesize on Google's servers (`docs/audio-licensing.md` § 4).
- The web app's chrome is English only: `scripts/strings.py` could emit a JSON table from the String Catalog for the page to read, then the other chrome languages follow.
- No browser has shown the web app's pairs board or near-miss hold, since `web/app/check.mjs` walks a fresh box — walk a seeded one;
  screen readers and keyboard-only use beyond Tab and Enter are unchecked too.
- The rules sheets' poster switch-over in `sprachposter`: re-measure every page against its A4 page now that the `fix(rules)` commits lengthened de, fr, it and es,
  regenerate every poster with a full `tools/build.sh` (needs WeasyPrint), then delete `templates/grammar/{fr-de,es-de,de-sw,de-uk,sw-de,uk-de}.html` and its README's "stays until" clause.


## Revisit when it grows

- "Know this already?" (owner, 2026-12-14: after 11.0 has been out a while): an area not yet started offers a short check, as placement's, and a passed one seeds it as known — placement as an ongoing skip-ahead rather than one look at the start (`docs/placement.md`).
- The web app as a PWA: a manifest and a service worker caching the page, bundle and catalog, so it opens offline and installs.
- The web app on a spross.net subdomain: the sync server's CORS list gains that origin (`docs/sync.md` § The wire).

- Nearby play for the memory game (owner, 2026-12: not now): two phones, each its own box, one board of concepts both have arrived, each drawing its own target —
  Nearby Connections reaches both platforms where MultipeerConnectivity reaches Apple only, and sharing which concepts a learner holds draws a privacy line (`MemoryGame`).
- The memory game has no on-screen clock, no celebration of a new record and no way to change the setup after a game; add them if players ask (`MemoryGame`, `MemoryResult`).

- A file transport for sync: the backup document in a folder Syncthing, Nextcloud or WebDAV keeps in step,
  free, with no server of ours, and working without Play services (`docs/sync.md`).
- iCloud as an extra, Apple-only sync transport (CloudKit private database) for learners whose devices are all Apple —
  never the foundation, since it serves none of the Android half (`docs/sync.md`).
- The sign-in mail could carry a link that opens the app (universal link / app link), once the domain serves the association files (`docs/sync.md` § Signing in).

- Example audio on the rules sheets, where a recording exists (`catalog/rules/README.md`).

- Placement on the web once the core loop lands in `web/app/`: a JS facade over `PlacementLadder`, `PlacementCheckRun` and `BoxEngine.start`,
  converting the Long seed `PlacementCheck.open` takes.

- A word taken back out of the queue and a report dismissed or cleared leave no deletion record, so another copy brings them back on import or sync (`BoxMerge`, beside `forgottenAt`).

- iPad before the first release with it: the 13-inch App Store screenshots, taken in a Release build, and a look at memory, a review card and listening at that size; the store keeps iPad support for good once it ships.
- Resetting a language: canceling the save sheet it opens leaves the reset confirmation unshown, though the code comment promises it (`backupExporter` in `BackupRow.swift` handles no cancel).

- Watch snapshot entry cap (`WatchSnapshotBuilder.ENTRY_CAP`, 120):
  due-first ranking keeps due cards on-watch,
  but revisit the cap if the active box outgrows it (`snapshots.md`).
- Android's `NumberReferenceTable` renders every band eagerly inside one `verticalScroll` —
  fine at today's ~50 rows, revisit if a band grows (`android/.../ui/NumberReference.kt`).
