# Backlog — session-discovered, out-of-scope issues
Out-of-scope issues, one pointered bullet each, filed by what happens next: ready for any session to build (bugs first), a question for the owner (ends in a recommended answer), a task only the owner can do (accounts, legal, going live), or later (opens with what it waits for); never a routine device check, since the owner tests on real hardware.
Neighbors: catalog content `../catalog/backlog.md`, web work `web-backlog.md`.

## Ready to build

- A word taken back out of the queue and a report dismissed or cleared leave no deletion record, so another copy brings them back on import or sync (`BoxMerge`, beside `forgottenAt`).
- Resetting a language: canceling the save sheet it opens leaves the reset confirmation unshown, though the code comment promises it (`backupExporter` in `BackupRow.swift` handles no cancel).
- iOS secondary buttons (`View.secondaryAction`): keep `.bordered` on iOS and fix label contrast via iOS's own tint/foreground rather than Material outlines.
- Missed letter-name tile (`LetterDrillRunState` / `showsAnswer`): keep the card closed on tile misses when there is no extra word or gloss to reveal.
- `l'` noun gender chip: add a quiet `m.` / `f.` chip beside `l'` headwords linking the rules sheet's `genus-marker` / `elision` section, fixing the color-only cue.
- `tools/FaceGen --seed` reads the retired `vocab-*.json` and a `../../content` that no longer exists —
  port it to the catalog join, or delete the tool if nothing uses it any more.

## Questions for the owner

- The repo grants nobody anything —
  there is no `LICENSE` file, while `docs/sync.md` plans a paid service around a free and open app;
  which licenses?
  Recommended: Apache-2.0 for app and kern, AGPL-3.0 for the sync server, CC BY-SA 4.0 for the catalog (`docs/source-license.md`).
- German's rules sheet has no plural section, so its always-present plural line links nothing —
  add a short one, and should `poster` hints allow app-only sections instead of squeezing the de-sw and de-uk A4 poster pages? (`catalog/rules/de.json`, `catalog/rules/README.md`)
  Recommended: yes to both, so the app is not held to a poster's page.

## Tasks for the owner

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

## Later

- Once Android has a Play listing: per-language asset packs, since the APK carries all of `catalog/audio/` (207 MB) (`plans/audio-delivery.md`).
- Once sync is live: paying for it (`docs/sync.md` § What it serves): a web checkout serves Android and direct installs,
  while iOS generally needs in-app purchase and its link-out rules moved in 2025 and differ by region, to be checked against the current guidelines before any paywall —
  web checkout plus Apple IAP on iOS, yearly with an optional supporter tier.
- Once 11.0 has been out a while (owner, 2026-12-14): "Know this already?", where an area not yet started offers a short check, as placement's, and a passed one seeds it as known — placement as an ongoing skip-ahead rather than one look at the start (`docs/placement.md`).
- Once the domain serves the association files: a link in the sign-in mail that opens the app (universal link / app link) (`docs/sync.md` § Signing in).
- If players ask (owner, 2026-12: not now): nearby play for the memory game: two phones, each its own box, one board of concepts both have arrived, each drawing its own target —
  Nearby Connections reaches both platforms where MultipeerConnectivity reaches Apple only, and sharing which concepts a learner holds draws a privacy line (`MemoryGame`).
- If players ask: an on-screen clock for the memory game, a celebration of a new record and a way to change the setup after a game (`MemoryGame`, `MemoryResult`).
- If learners want sync without an account: a file transport, the backup document in a folder Syncthing, Nextcloud or WebDAV keeps in step,
  free, with no server of ours, and working without Play services (`docs/sync.md`).
- If Apple-only learners ask: iCloud as an extra, Apple-only sync transport (CloudKit private database) for learners whose devices are all Apple —
  never the foundation, since it serves none of the Android half (`docs/sync.md`).
- Once enough of their examples have recordings: example audio on the rules sheets (`catalog/rules/README.md`).
- If the active box outgrows it: the watch snapshot entry cap (`WatchSnapshotBuilder.ENTRY_CAP`, 120):
  due-first ranking keeps due cards on-watch until then (`snapshots.md`).
- If a number band grows: Android's `NumberReferenceTable` renders every band eagerly inside one `verticalScroll` —
  fine at today's ~50 rows (`android/.../ui/NumberReference.kt`).
