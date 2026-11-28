# Audio delivery: an Android install carries only the pair's recordings
What remains of per-language audio delivery: Android, once Spross has a Play listing.
Neighbors: the iOS half as built, `../distribution.md` § iPhone — recording packs; the backlog line `../backlog.md` "Android ships every recording".

## Where it stands

- **iOS shipped (2026-11-28).**
  The App Store build bundles no recordings; each language is an Apple-hosted Background Assets pack, `audio-<lang>`,
  holding `audio/<lang>/` with its manifest at the catalog-relative paths.
  `RecordingPacks.swift` resolves files and fetches the pair's packs, target first, on every language change and on foreground;
  a landed pack reloads the catalog, and until then the language is in `en`'s former no-manifest state, where every surface falls to the voice.
  Debug still bundles everything.
- **Android ruling (2026-09-24):** the sideloaded APK stays full and offline;
  the thin build is a Play AAB with Play Asset Delivery, which needs a Play listing first.
  App Bundle language splits key on the DEVICE locale, not the learning target, so they are no route.

## Measure

`catalog/audio/` was 207 MB on 2026-11-28 (de 47, uk 28, fr 25, eo 24, sw 23, en 21, it 20, es 19).
Android stores every mp3 uncompressed (`android/build.gradle.kts`), because `openFd` answers only for a stored entry;
deflating would save ~6% and break `openFd`.

## Android with Play Asset Delivery

1. `build(android): a Play AAB beside the APK`:
   `release.yml` builds `bundleRelease` with one on-demand asset pack per language (`audio_<lang>`, Gradle `assetPack` modules),
   and the base module's asset sync excludes `audio/**` for the bundle only, so the APK stays full.
2. `feat(android): recordings come from Play asset packs where the install does not bundle them`:
   the mirror of `RecordingPacks.swift`.
   On-demand packs land as files (`AssetPackLocation.assetsPath()`),
   so `openRecording` gains a file branch (`ParcelFileDescriptor` → `AssetFileDescriptor`) ahead of `assets.openFd`,
   and `AssetCatalogSource` reads a missing `audio/<lang>/manifest.json` from the pack.
   Fetch on `activate`, `switchSource` and resume; a landed pack reloads the catalog and refreshes audibility and trainer content.
   Which packs a pair needs (target, then source) then has two readers and moves into kern.
3. Docs: `distribution.md` gains the Play route; `audio-licensing.md` § 1 names it.

A pack arriving mid-drill takes effect at the next composition, not in the running task.
