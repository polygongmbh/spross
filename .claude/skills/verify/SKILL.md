---
name: verify
description: Runtime-verify Spross iOS changes on the simulator — build, install, drive with idb taps, screenshot evidence.
---

# Verify Spross on the iOS Simulator

Mac-only. On a Linux/cloud session this skill does nothing: skip it without comment.
Scope it to the diff: where no UI is added or rearranged (a removal, a rename), the build below is the whole verification — stop there.

Build (also the commit gate):

```sh
xcodebuild -project Spross.xcodeproj -scheme Spross \
  -destination 'platform=iOS Simulator,name=iPhone 17' build
```

Install + launch: `xsim` (the maintainer's dotfiles helper, `xsim --help`) builds into
`build/xcode.noindex`, installs on a simulator by name (a booted one first) and passes
everything after `--` to the app:

```sh
xsim -- -uitest-source de -uitest-target sw -uitest-screen box
xsim --no-build --shot build/shots/box.png -- -readAloud off
```

A clean slate is `xsim --release --clean`: it uninstalls and reinstalls the Release app
(`net.spross.app`), never the Dev app (`net.spross.dev`), whose box is the operator's own.
Release takes no `-uitest-*` flags, so drive a clean run with idb.

## Keep it quiet

Launch with `-readAloud off` (`xsim -- -readAloud off`, on every `--shot` run too);
`scripts/android-emu.sh` does the same through `--es readAloud off`.
Autoplay is silenced for that launch only, as the in-app toggle would be;
every launch starts reading aloud again (`docs/audio.md`).

Drive a session muted unless the change under test IS the audio: a produce card
that would have asked by ear falls back to its source prompt, which is the
screenshot evidence that no audio path was taken. The verdict chimes are NOT
covered — deliberately, on both platforms — but they only fire on an answer.

## Drive with idb; reach for a flag only where it cannot

idb drives a finger. Anything a thumb could do — typing, tapping, scrolling — goes
through idb, against an element read out of `describe-all`. The `-uitest-*` flags are
for the two things no finger reaches:

- **seeding state** the UI cannot author — `-uitest-source de -uitest-target sw`
  (skip onboarding with that profile), `-uitest-streak N`, `-uitest-level N`,
  `-uitest-misses N`, `-uitest-record 1`, `-uitest-seed N` (pins which task every
  drill draws, so one particular verdict or Sprosse needs no relaunch lottery),
  `-uitest-trees <age 0…1>` (a fabricated box of that age on Home's trees and on
  the round summary's tree), `-uitest-grown <age 0…1>` (the box itself grown to that age
  with real schedules, saved, so the Box screens and their counts show it too), and the Watch's `-uitest-snapshot`;
- **instrumentation** — `-uitest-sound 1` and `-uitest-pronounce <form>` print WHICH
  branch played, which no screenshot shows.

`-uitest-memory <topic>` opens the memory game on that topic, and `-uitest-memory-faces <faces>` deals it face up at once.
On the iOS 27.2 simulator idb 1.7.8 loses every tap (`dtuhidd … invalidated`), so there a flag or Android stands in.

`-uitest-screen box`, `-uitest-autostart 1`, `-uitest-reveal 1`, `-uitest-close 1` and
the rest are navigation: idb reaches them all, and the flag only saves taps. Prefer the
flag on a long path (Box settings is ~20 flick-swipes), idb on a short one.

Screenshots: `xsim --shot build/shots/x.png`, or `xcrun simctl io <UDID> screenshot build/shots/x.png` mid-run (gitignored, never `/tmp`) (1206x2622 px = 402x874 pt on iPhone 17; divide px by 3 for tap points).

## Taps/swipes — use idb, NOT cliclick/osascript

cliclick and System Events need accessibility permission (not granted).
fb-idb drives CoreSimulator HID directly:

```sh
brew install idb-companion   # the companion daemon
pipx install fb-idb          # the idb CLI client (built once; survives across sessions)
idb ui describe-all --udid <UDID>                    # the whole accessibility tree
idb ui describe-point <x> <y> --udid <UDID>          # one element under a point
idb ui tap <x> <y> --udid <UDID>                     # logical points
idb ui text 'hallo' --udid <UDID>                    # types into the focused field
idb ui swipe 200 750 200 150 --duration 0.05 --udid <UDID>   # flick-scroll
```

`--udid` starts that simulator's companion on its own — no `idb_companion &`, no `IDB_COMPANION` port.

`describe-all` is the one to reach for first: it returns every element as JSON with
its label, value and frame, so a run taps what it can NAME rather than a coordinate
guessed off a screenshot, and asserts on a value (`Aussprache vorlesen` = `an`/`aus`)
instead of on pixels. A tap costs ~0.2 s, `ui text` ~0.2 s.

`ui text` is how a typed answer gets in — the sim takes no host keystrokes without an
Accessibility grant. Read the prompt out of `describe-all`, then type the answer that
fits it: that ordering is why an unseeded drill RNG is no problem for a typed answer.

The iPhone Duo has no simulator here: the owner checks it on their own, so tell them what to look at.

Box documents (per-target, progress evidence) live in the shared app group:
`~/Library/Developer/CoreSimulator/Devices/<UDID>/data/Containers/Shared/AppGroup/*/box/box-<target>.json`
(`source`/`target` top-level keys carry the join stamp).

Flows worth driving: onboarding (clean install), Box screen settings section
(~20 flick-swipes down from top of Box screen).
