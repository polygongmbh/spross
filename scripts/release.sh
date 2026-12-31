#!/bin/sh
# Cut a release — usage: --help.
usage() { cat <<'EOF'
Usage: scripts/release.sh [--check] [--no-app] VERSION

Cuts a release: changelog heading, version increment, build verification, tag, push,
then the Release app on your iPhone where xdevice is installed.

  VERSION      major.minor[.patch], minor and patch below 100, e.g. 5.7 or 5.7.2
  --check      everything up to the tag, nothing written to origin
  --no-app     skip the app build and the install (Linux/cloud, no Xcode)
  -h, --help   this text

Review and order the changelog entries first (docs/release.md);
an empty '## Unreleased' is refused.
EOF
}
set -eu
cd "$(dirname "$0")/.."

CHECK=0; APP_GATE=1; VERSION=''
for arg in "$@"; do
  case "$arg" in
    --check)  CHECK=1 ;;
    --no-app) APP_GATE=0 ;;
    -h|--help) usage; exit 0 ;;
    -*) echo "error: release: unknown option '$arg' (see --help)" >&2; exit 2 ;;
    *) VERSION="$arg" ;;
  esac
done

case "$VERSION" in
  '') usage >&2; exit 2 ;;
esac
# Android's versionCode is derived from the name (5.7.2 → 50702), so a minor or patch
# reaching 100 would collide with the next component up.
echo "$VERSION" | awk -F. '
  NF < 2 || NF > 3 || $1 !~ /^[0-9]+$/ || $2 !~ /^[0-9]+$/ || (NF == 3 && $3 !~ /^[0-9]+$/) {
    print "error: version must read major.minor or major.minor.patch" > "/dev/stderr"; exit 1 }
  $2 >= 100 || $3 >= 100 {
    print "error: minor and patch stay under 100 — versionCode packs them two digits wide" > "/dev/stderr"; exit 1 }
'

# why: a release cut on a stale base would tag a build missing what another device already pushed.
BRANCH=$(git rev-parse --abbrev-ref HEAD)
git fetch --quiet --tags origin
if git rev-parse -q --verify "refs/remotes/origin/$BRANCH" >/dev/null \
  && ! git merge-base --is-ancestor "origin/$BRANCH" HEAD; then
  echo "error: origin/$BRANCH has commits this branch lacks — rebase onto it first" >&2
  exit 1
fi

# A rule of thumb: two feat commits or a sweep of dozens usually means a minor
# A feat that only sharpens behavior already there reads as a patch just as easily,
# so the call is the releaser's and this only prints the counts.
LAST=$(git describe --tags --abbrev=0 --match 'v*' 2>/dev/null || true)
if [ -n "$LAST" ]; then
  FEATS=$(git log --oneline "$LAST..HEAD" --grep '^feat' | wc -l | tr -d ' ')
  COMMITS=$(git log --oneline "$LAST..HEAD" | wc -l | tr -d ' ')
  echo "Since $LAST: $COMMITS commits, $FEATS of them feat."
fi

# why: the tag's run fills App Store Connect from this file, so last release's text would ship again.
if ! grep -q '^• ' marketing/whats-new.md || { [ -n "$LAST" ] && git diff --quiet "$LAST" -- marketing/whats-new.md; }; then
  echo "error: marketing/whats-new.md holds no new App Store text — write this release's (docs/release.md)" >&2
  exit 1
fi

if git rev-parse -q --verify "refs/tags/v$VERSION" >/dev/null; then
  echo "error: v$VERSION already exists — pick the next number" >&2
  exit 1
fi

# The section may already be cut by hand; only an untouched '## Unreleased' is renamed.
if ! grep -q "^## $VERSION\( \|$\)" CHANGELOG.md; then
  SECTION=$(awk '/^## Unreleased/ { inside = 1; next } inside && /^## / { exit } inside' CHANGELOG.md)
  BODY=$(printf '%s\n' "$SECTION" | tr -d ' \n')
  if [ -z "$BODY" ]; then
    echo "error: '## Unreleased' is empty — write what moved for the LEARNER first" >&2
    echo "       (what earns an entry: docs/release.md)" >&2
    exit 1
  fi
  ENTRIES=$(printf '%s\n' "$SECTION" | awk '/^- / { n++ } END { print n + 0 }')
  if [ "$ENTRIES" -ge 3 ]; then
    for LINE in Summary Zusammenfassung; do
      printf '%s\n' "$SECTION" | grep -q "^$LINE: " || {
        echo "error: '## Unreleased' has no '$LINE:' line — the version in one sentence (docs/release.md)" >&2
        exit 1
      }
    done
  fi
  awk -v v="$VERSION" -v d="$(date +%F)" '
    /^## Unreleased/ && !done { print "## Unreleased"; print ""; print "## " v " — " d; done = 1; next }
    { print }
  ' CHANGELOG.md > CHANGELOG.md.tmp && mv CHANGELOG.md.tmp CHANGELOG.md
  echo "CHANGELOG.md  → ## $VERSION — $(date +%F)"
fi
scripts/release-notes.sh "$VERSION" >/dev/null

awk -v v="$VERSION" '
  /^ *MARKETING_VERSION:/ { sub(/:.*/, ": " v) } { print }
' project.yml > project.yml.tmp && mv project.yml.tmp project.yml
grep -q "MARKETING_VERSION: $VERSION" project.yml || { echo "error: MARKETING_VERSION not rewritten" >&2; exit 1; }
echo "project.yml   → MARKETING_VERSION: $VERSION"

# Spross.xcodeproj is generated and gitignored, so it keeps the OLD number until this
# runs — without it a local build installs $VERSION's code stamped as its predecessor.
if command -v xcodegen >/dev/null 2>&1; then
  xcodegen generate --use-cache --cache-path build/xcodegen-cache --quiet
  echo "Spross.xcodeproj regenerated."
fi

# why: every gate runs before the tag exists — the tag triggers the release workflow, whose
# publish step will not overwrite a GitHub release that stands, so a red after the push costs the version.
echo "Gates…"
# The pre-commit hook's text lints run only on a clone that set hooksPath —
# so a release is where their absence would otherwise first show.
python3 scripts/catalog-format.py --check >/dev/null
python3 scripts/strings.py --check-format apple/App/Sources/Resources/Localizable.xcstrings
python3 scripts/chrome.py >/dev/null
python3 scripts/card-parity.py --check
python3 scripts/doc-header.py --check
python3 scripts/audio/coverage.py --check >/dev/null
python3 scripts/turn-machine-homes.py --check
./gradlew --console=plain -q :kern:jvmTest :android:testDebugUnitTest

# The app gate is the only one that sees a Swift call site: a Kotlin change can leave
# every Kotlin gate green and still fail to compile against the framework
# (docs/build.md: a Kotlin default value does not cross). Unsigned simulator build — a signing or
# provisioning failure is the Mac's, never the release's.
if [ "$APP_GATE" -eq 1 ] && command -v xcodebuild >/dev/null 2>&1; then
  SIM=$(xcrun simctl list devices available | awk -F' \\(' '/^ +iPhone/ { print $1; exit }' | sed 's/^ *//')
  [ -n "$SIM" ] || { echo "error: no iPhone simulator installed — pass --no-app to skip" >&2; exit 1; }
  echo "App build ($SIM)…"
  xcodebuild -project Spross.xcodeproj -scheme Spross \
    -destination "platform=iOS Simulator,name=$SIM" \
    -derivedDataPath build/xcode.noindex -quiet build
fi

if [ "$CHECK" -eq 1 ]; then
  echo "Green. --check, so nothing was committed; the two edited files are in the tree."
  exit 0
fi

# --only: another party's work may be staged or in flight, and none of it is this release.
git commit -m "chore: release $VERSION" --only CHANGELOG.md project.yml marketing/whats-new.md
git tag "v$VERSION"
# --atomic: the tag starts the store run, so it goes up only together with its branch.
git push --atomic origin "$BRANCH" "v$VERSION"

cat <<DONE

v$VERSION is pushed — .github/workflows/release.yml builds it from the tag.
DONE

# The release stands by now, so an iPhone out of reach only earns a note.
if [ "$APP_GATE" -eq 1 ] && command -v xdevice >/dev/null 2>&1; then
  echo "Installing on your iPhone…"
  xdevice --release || echo "note: not installed — retry with: xdevice --release" >&2
fi
