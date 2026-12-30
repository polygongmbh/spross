# Backlog — session-discovered, out-of-scope issues
Out-of-scope issues, one pointered bullet each, filed by who moves them next: the owner, a decision (ends in its question), ready for any session, or revisit when it grows.
Neighbors: catalog content `../catalog/backlog.md`, web work `web-backlog.md`.

## Needs the owner

- Sync stays hidden on the phones (`SyncProtocol.DEFAULT_BASE_URL` unset) until it has run end to end on two real devices, then gets back its changelog line ("Sync, free during the beta, keeps your progress the same on all your phones once you sign in with your email address."); its live setup: the SMTP account for `/srv/spross-sync/.env` (until then sign-in codes only reach `docker logs spross-sync`),
  the App Store privacy label and Play data-safety form for email address and app activity,
  the exact name and processing agreement of the host the privacy page names (`web/privacy.html`),
  and a DNS record for `sync.spross.net` (`server/deploy/Caddyfile.site`).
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
- Real hardware once: on the emulator with a hardware keyboard, Enter after `input text` could walk focus onto the session top-bar mute toggle and flip it, probably an emulator artifact (`android/.../ui/SessionScreen.kt` top bar).

## Needs a decision

- The repo grants nobody anything —
  there is no `LICENSE` file, while `docs/sync.md` plans a paid service around a free and open app;
  the options and what constrains them are `docs/source-license.md`, and the decision is the owner's.
- `tools/FaceGen --seed` reads the retired `vocab-*.json` and a `../../content` that no longer exists —
  port it to the catalog join or delete it.
- German's rules sheet has no plural section, so its always-present plural line links nothing —
  add a short one, and should `poster` hints allow app-only sections instead of squeezing the de-sw and de-uk A4 poster pages? (`catalog/rules/de.json`, `catalog/rules/README.md`)

## Ready

### Apps & tooling
- iOS secondary buttons (`View.secondaryAction`): keep `.bordered` on iOS and fix label contrast via iOS's own tint/foreground rather than Material outlines.
- Missed letter-name tile (`LetterDrillRunState` / `showsAnswer`): keep the card closed on tile misses when there is no extra word or gloss to reveal.
- `l'` noun gender chip: add a quiet `m.` / `f.` chip beside `l'` headwords linking the rules sheet's `genus-marker` / `elision` section, fixing the color-only cue.

## Revisit when it grows

- Android ships every recording: the APK carries all of `catalog/audio/` (207 MB), and per-language Play asset packs wait on a Play listing (`plans/audio-delivery.md`).
- Paying for hosted sync (`docs/sync.md` § What it serves): a web checkout serves Android and direct installs,
  while iOS generally needs in-app purchase and its link-out rules moved in 2025 and differ by region, to be checked against the current guidelines before any paywall —
  web checkout plus Apple IAP on iOS, yearly with an optional supporter tier.
- "Know this already?" (owner, 2026-12-14: after 11.0 has been out a while): an area not yet started offers a short check, as placement's, and a passed one seeds it as known — placement as an ongoing skip-ahead rather than one look at the start (`docs/placement.md`).

- Nearby play for the memory game (owner, 2026-12: not now): two phones, each its own box, one board of concepts both have arrived, each drawing its own target —
  Nearby Connections reaches both platforms where MultipeerConnectivity reaches Apple only, and sharing which concepts a learner holds draws a privacy line (`MemoryGame`).
- The memory game has no on-screen clock, no celebration of a new record and no way to change the setup after a game; add them if players ask (`MemoryGame`, `MemoryResult`).

- A file transport for sync: the backup document in a folder Syncthing, Nextcloud or WebDAV keeps in step,
  free, with no server of ours, and working without Play services (`docs/sync.md`).
- iCloud as an extra, Apple-only sync transport (CloudKit private database) for learners whose devices are all Apple —
  never the foundation, since it serves none of the Android half (`docs/sync.md`).
- The sign-in mail could carry a link that opens the app (universal link / app link), once the domain serves the association files (`docs/sync.md` § Signing in).

- Example audio on the rules sheets, where a recording exists (`catalog/rules/README.md`).

- A word taken back out of the queue and a report dismissed or cleared leave no deletion record, so another copy brings them back on import or sync (`BoxMerge`, beside `forgottenAt`).

- Resetting a language: canceling the save sheet it opens leaves the reset confirmation unshown, though the code comment promises it (`backupExporter` in `BackupRow.swift` handles no cancel).

- Watch snapshot entry cap (`WatchSnapshotBuilder.ENTRY_CAP`, 120):
  due-first ranking keeps due cards on-watch,
  but revisit the cap if the active box outgrows it (`snapshots.md`).
- Android's `NumberReferenceTable` renders every band eagerly inside one `verticalScroll` —
  fine at today's ~50 rows, revisit if a band grows (`android/.../ui/NumberReference.kt`).
