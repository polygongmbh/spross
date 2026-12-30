# Web backlog — browser app and marketing site
Open web work, one pointered bullet each, filed by who moves it next: the owner, a decision (ends in its question), ready for any session, or revisit when it grows.
Neighbors: native app and kern backlog `backlog.md`, web app plan `plans/web-companion.md`, marketing site plan `plans/website.md`.

## Needs the owner

- The web app is built but not deployed: look at it locally (`scripts/web-app.sh --help`), deploy with `scripts/web-app.sh --deploy --caddy`,
  open `https://spross-sync.polygon.gmbh/app/` on a phone and a desktop, then link it from `README.md` and the marketing page (`design.md` § The web app).
- Reconcile the `website` branch (`../app-website` worktree, `plans/website.md`) with `main` and decide what of it ships.

## Needs a decision

- `web/site.js` runs its own numbers ramp beside kern's `NumbersRun` —
  should the site read kern's JS export instead?
- `web/site.css` and `web/app/src/jsMain/resources/app.css` both restate kern's palette by hand —
  export `Palette` as CSS variables through a facade so kern is their one source?

## Ready

- Before the web app goes public, `web/privacy.html` and the legal page name what stays in the browser, that the box goes to the sync server once signed in,
  and that Chrome's "Google" voices synthesize on Google's servers (`audio-licensing.md` § 4).
- The web app's chrome is English only: `scripts/strings.py` could emit a JSON table from the String Catalog for the page to read, then the other chrome languages follow.
- No browser has shown the web app's pairs board or near-miss hold, since `web/app/check.mjs` walks a fresh box — walk a seeded one;
  screen readers and keyboard-only use beyond Tab and Enter are unchecked too.

## Revisit when it grows

- The web app as a PWA: a manifest and a service worker caching the page, bundle and catalog, so it opens offline and installs.
- The web app on a spross.net subdomain: the sync server's CORS list gains that origin (`sync.md` § The wire).
- Placement on the web once the core loop lands in `web/app/`: a JS facade over `PlacementLadder`, `PlacementCheckRun` and `BoxEngine.start`,
  converting the Long seed `PlacementCheck.open` takes.
