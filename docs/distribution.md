# Distribution — getting builds onto other people's phones
How builds reach other people's phones: the pipeline, signing, and each platform's install route.
Neighbors: cutting a release and the changelog `release.md`; the install steps a learner follows `../README.md` § Install.

One GitHub Actions run, `.github/workflows/release.yml`, builds every route from the tag.
Android is in no store:
the APK is attached to the GitHub release, and Obtainium installs and updates it.
iPhone reaches the App Store and TestFlight from one App Store Connect upload,
with the recordings beside it as one asset pack per language.

## Secrets

Set once, in Settings › Secrets and variables › Actions.

| Secret | What it is |
| --- | --- |
| `SPROSS_KEYSTORE_BASE64` | the release keystore, base64 |
| `SPROSS_KEYSTORE_PASSWORD` | its password (key and store share one) |
| `SPROSS_KEY_ALIAS` | `spross` |
| `APPSTORE_API_PRIVATE_KEY` | App Store Connect API key `.p8`, base64 |
| `APPSTORE_API_KEY_ID` | that key's ID |
| `APPSTORE_API_ISSUER_ID` | the issuer UUID, one per Apple team |
| `APPLE_DISTRIBUTION_P12` | the team's Apple Distribution certificate with its private key, `.p12`, base64 |
| `APPLE_DISTRIBUTION_P12_PASSWORD` | the password the `.p12` was exported with |

The first three are enough to ship Android:
the release job waits for the iPhone build but does not depend on it, so an Apple credential that is missing or expired costs the App Store upload, not the release.

The Android key exists and is never made again: Obtainium and Android pin the signature, so a re-keyed APK is a different app to every install.
The App Store Connect key is generated in App Store Connect › Users and Access › Integrations with the **App Manager** role, downloadable exactly once;
`base64 -i AuthKey_XXX.p8 | pbcopy` turns it into the secret.

The distribution certificate is created once by an Admin or the Account Holder:
Xcode › Settings › Accounts › the team › Manage Certificates › `+` › Apple Distribution.
In Keychain Access, under My Certificates, the "Apple Distribution: …" entry with its key exports as `.p12`;
`base64 -i dist.p12 | pbcopy` turns it into the secret.
It is the only certificate the pipeline signs with (`release.yml` says why).
It expires after a year; a renewed one replaces both secrets, and the next run replaces every profile still on the old one.

**The Android key is unrepeatable.**
Android pins an app's signature:
a differently-signed APK is a different app to every device that already has this one, with uninstall as the only path across.
Back the keystore up off the machine.

## iPhone — signing

Locally every target signs automatically, as `project.yml` sets it.
The release run signs manually, with one profile per bundle id that `scripts/asc-profiles.py` finds or creates on the imported distribution certificate,
`Spross App Store <bundle id>`.
Each target gets its own through `SPROSS_PROFILE_<target>`, which `project.yml`'s `PROVISIONING_PROFILE_SPECIFIER` reads and which stays empty locally.
A profile that is invalid, expired or on another certificate is replaced, so no profile is kept as a secret.
`--dry-run` reports each profile's state against the real account and changes nothing.

## Signing a release APK locally

The environment names the key —
the same three variables CI sets, so there is one route in and a locally cut APK installs over a released one:

```sh
. <key-dir>/android-release.env # exports SPROSS_KEYSTORE, SPROSS_KEYSTORE_PASSWORD, SPROSS_KEY_ALIAS
./gradlew :android:assembleRelease
```

Without `SPROSS_KEYSTORE` the packaging task fails and names what is missing, rather than leaving an `android-release-unsigned.apk` behind:
Android's installer rejects an unsigned APK outright —
there is no unknown-sources toggle for it, and every APK on every device, Play Store ones included, carries a self-signed key.
Debug builds and the test gates are unaffected; the demand lands on `packageRelease` alone.

## The app id, and when it stops being free

`net.spross.app`, the same string on both platforms —
the reversed domain plus the app-name slot, which is what every cross-platform toolchain seeds into both anyway.
What binds it, on each side:

- **Android** — the first installed release APK.
  The `applicationId` *is* the app's identity there, so a renamed one is a second, unrelated app:
  installed alongside the first, unable to reach its data directory, and invisible to Obtainium until every user re-adds it by hand.
  No store publication is needed for this to bind.
- **iOS** — the App Store Connect record, which exists, so the id is bound.
  Moving that one alone would also break the match and orphan `group.net.spross.data`, the container the widget and watch share in a release build (`project.yml` `APP_GROUP_ID`; debug uses its own group, `group.net.spross.dev`, under the same polygon team).

## Challenge links — the site's half

A shared numbers challenge is `https://spross.net/c?<code>`, and it opens the app only where spross.net vouches for it.
`scripts/build-web.sh` ships `web/.well-known/` with the site:
`apple-app-site-association` names both iOS app ids under the team,
and `assetlinks.json` has to name `net.spross.app` with the release key's SHA-256 (`keytool -list -v -keystore "$SPROSS_KEYSTORE"`).
Until a file answers at `https://spross.net/.well-known/…`, the link opens `web/c.html`, whose button opens the app through `spross://challenge/<code>`.

## Impressum and privacy policy — the gate before anyone outside sees a build

Both live in the app itself, on the About screen each phone reaches from Box settings:
the provider identification § 5 DDG asks a German company for, and a link to `https://spross.net/privacy`, which App Review wants reachable in-app as well as in App Store Connect.
Neither is optional once a build leaves the team.

The Impressum carries the registry facts themselves —
company, address, managing director, register entry, VAT id —
in `apple/App/Sources/Resources/Localizable.xcstrings` under `legal.*`.
They are the same values the DSA trader declaration publishes on the App Store product page, so the two say one thing or they contradict each other.

The page is `web/privacy.html`, served at `https://spross.net/privacy`;
App Store Connect demands the same URL for the listing and for external TestFlight testers.

## The privacy manifest

Each shipped bundle carries its own `PrivacyInfo.xcprivacy` at its root —
app, widget, watch app, watch complication —
because App Store Connect scans every binary in the package and the app's manifest does not speak for the ones beside it.
Only the app reaches a required-reason API, `UserDefaults`.
Reaching for another one —
a file timestamp, free disk space, the boot time, the active keyboards —
obliges the manifest of the bundle that calls it to name the category and a reason code, or the upload comes back as ITMS-91053.

## Android — Obtainium

Add `https://github.com/polygongmbh/spross` as a GitHub app in [Obtainium](https://github.com/ImranR98/Obtainium);
it picks `spross-<version>.apk` off each release and offers the update.
The repo being public is what makes this work without a token.
Direct download from the release page installs the same file.

The version at the foot of the box carries that link —
the build a learner is running is what an update is about, so the version is the control rather than a button beside it.
It fires `obtainium://add/<repo url>`, which lands on Obtainium's prefilled Add-App screen, and offers the choice between Obtainium and a direct download when nothing answers the scheme.
The app checks for nothing itself —
it declares no `INTERNET` permission and hands every URL to another app.

Obtainium reads the tag as the version and reconciles it against the APK's `versionName`, which is why the workflow derives one from the other.
A tag whose shape stops matching the name would leave it unable to tell the two apart, and it disables update detection for the app rather than guessing.

## iPhone — TestFlight

The tag's iPhone output is the App Store Connect upload.
The two audiences run on separate clocks:

- **Internal testers** — up to 100 people holding a role on the App Store Connect team.
  No Beta App Review: the build is installable minutes after processing.
- **External testers** — up to 10 000, reachable by a public link, no UDID and no team role.
  The first build of a version needs Beta App Review, historically about a day and lately often several.
  Submitting is a step in the App Store Connect UI, not something the tag does.

A build queued for external review is already live for internal testers, so there is no reason to wait on the review before testing.
Builds expire after 90 days.

The upload needs an app record to exist in App Store Connect, and it is the step that freezes the bundle id.
A failed upload fails the iPhone job but not the release —
the GitHub release is the delivery that must not depend on Apple being up, so the APK publishes anyway.
`CFBundleVersion` is the workflow's run number, which never repeats, because App Store Connect rejects a build number it has already seen for a version.

## iPhone — recording packs

The App Store build carries no recordings:
a Release build drops `catalog/audio/` from the product (`project.yml`), which keeps the download under the cellular limit.
Each language's `catalog/audio/<lang>/` is an Apple-hosted Background Assets pack, `audio-<lang>`,
which the app downloads for the learner's pair (`RecordingPacks.swift`) through its downloader extension, `SprossDownloader`.
Debug builds bundle every recording and fetch nothing.

`scripts/audio-packs.py upload`, the tag's step before the archive, packages and uploads each language whose manifest changed,
then puts each new version into the app's iOS review draft in App Store Connect, opening one where none is.
The tag `audio-pack/<lang>/<manifest hash>` marks an uploaded manifest, so an unchanged pack is never uploaded again.
A patch release uploads none: each upload is another review, so changed packs wait for the next minor or major,
and `scripts/audio-packs.py upload` run by hand with the App Store Connect key sends them with a patch where one needs them.
Apple serves a pack version independently of the build:
internal TestFlight testers get the newest processed version at once,
while external testers and the App Store get a version only after review.
The run's last job, `scripts/app-store-review.py`, waits until Apple has processed the build,
opens the App Store version with that build and `marketing/whats-new.md` as its What's New,
adds it to the same draft and submits it, so a version and the packs it may need go to review together.
`scripts/audio-packs.py draft` adds a language by hand where the upload's draft step failed,
and `app-store-review.py --no-submit` prepares a release without submitting it.
A pack only ever answers for the paths it holds, and every surface speaks with the live voice while one is missing,
so an app version that is ahead of its packs plays what it can.

Each language's pack can be built locally with `scripts/audio-packs.py build`.
The packs cannot reach a simulator, a Debug build or a `devicectl` install, because Apple hosts them for App Store and TestFlight installs only.
`SprossDownloader` signs like every other target:
its bundle id, `net.spross.app.downloader`, is registered with the App Groups capability on `group.net.spross.data`.

## iPhone — App Store

Spross is listed at `https://apps.apple.com/app/id6810577722`, Apple Watch app included.
A release reaches it from the same App Store Connect build TestFlight serves, submitted for App Review in the App Store Connect UI.
