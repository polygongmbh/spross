# Web backlog — browser app and marketing site
Open web work, one pointered bullet each, filed by what happens next: ready for any session to build (bugs first), a question for the owner (ends in a recommended answer), a task only the owner can do (accounts, legal, going live), or later (opens with what it waits for).
Neighbors: native app and kern backlog `backlog.md`, web app plan `plans/web-companion.md`, marketing site plan `plans/website.md`.

## Ready to build

- Before the web app goes public, `web/privacy.html` and the legal page name what stays in the browser, that the box goes to the sync server once signed in,
  and that Chrome's "Google" voices synthesize on Google's servers (`audio-licensing.md` § 4).
- No browser has shown the web app's pairs board or near-miss hold, since `web/app/check.mjs` walks a fresh box — walk a seeded one;
  screen readers and keyboard-only use beyond Tab and Enter are unchecked too.
- The web app's chrome is English only: `scripts/strings.py` could emit a JSON table from the String Catalog for the page to read, then the other chrome languages follow.
- `web/site.css` and `web/app/src/jsMain/resources/app.css` both restate kern's palette by hand —
  export `Palette` as CSS variables through a facade so kern is their one source.

## Questions for the owner

- What of the `website` branch (`../app-website` worktree, `plans/website.md`) ships?
  Recommended: rebase it onto `main` and choose from a local preview.
- `web/site.js` runs its own numbers ramp beside kern's `NumbersRun` —
  should the site read kern's JS export instead?
  Recommended: no, a small demo stays light without the kern bundle.

## Tasks for the owner

- The web app is built but not deployed: look at it locally (`scripts/web-app.sh --help`), deploy with `scripts/web-app.sh --deploy --caddy`,
  open `https://spross-sync.polygon.gmbh/app/` on a phone and a desktop, then link it from `README.md` and the marketing page (`design.md` § The web app).

## Later

- Once the web app is live: installing it as a PWA, a manifest and a service worker caching the page, bundle and catalog, so it opens offline and installs.
- Once the web app moves to a spross.net subdomain: the sync server's CORS list gains that origin (`sync.md` § The wire).
- Once the core loop lands in `web/app/`: placement on the web, a JS facade over `PlacementLadder`, `PlacementCheckRun` and `BoxEngine.start`,
  converting the Long seed `PlacementCheck.open` takes.
