# Sync — the account, the wire and the server
One learner's boxes on several devices through an email account on our server: what it serves, why it is an account, what a client in any language implements, and how the server runs and is deployed.
Neighbors: the document a sync carries and the merge every sync runs `snapshots.md`, the client and its errors in KDoc (`kern/src/appMain/…/sync`, the wire's constants and input reading in `commonMain`), the server in KDoc (`server/`), the screens `design.md`.

The server keeps, per account, an email address, its devices' tokens and one box document with the version it is at.
It never merges: the devices merge with `BoxMerge` and push the result.

## What it serves

- **Two phones, one box**: an iPhone and an Android phone without Play services,
  so neither iCloud (no Android client) nor Firebase (no push without Play services) can carry it,
  and a sync runs on triggers rather than a push channel.
- **The devices merge, the server stores**: an import and a sync run the one rule in kern,
  so the server needs no copy of it and never reads the document.
- **Hosted sync is the paid convenience, never the language**:
  the app, the catalog and self-hosting stay free;
  charging for language packs would sell the breadth the app is built on, and an open repo makes a content paywall forkable anyway.
  Sync is free and labelled beta until then; an account's `entitlement` is where a subscription attaches.
- Out of scope: server-side merging, per-answer live sync, and anything across learners —
  though the account is what a second learner would one day be reached through.

## Why an email account (owner's ruling, 2026-12-12)

Sync is an email account with sign-in by a mailed code, and the box document is stored on the server in the clear.
Privacy here means not being obnoxious and not withholding what people expect:
signing in with an address and getting back in by mail is what a learner expects of a sync,
and losing every synced copy with a lost key is not.
So there is no end-to-end encryption and no key-based pairing;
the document is protected by TLS in transit and ordinary server hygiene (no access log, tokens stored as hashes, idle accounts deleted).
A proposal to encrypt the document end to end reopens this ruling rather than following from privacy by default.

## Signing in

- **By mail.** The learner types an address; the server mails a 6-digit code, good for 10 minutes.
  The code traded in returns a device token, and the first sign-in with an address creates its account.
  No password.
- **By another device.** A signed-in device asks for a link code — 8 symbols of Crockford base32, good for 10 minutes and once —
  and shows it as a QR of `<server>/signin#<code>` and as the code in two groups of four.
  The other device scans or types it and gets its own token, no mail round trip.
  A bare code signs in on `SyncProtocol.DEFAULT_BASE_URL`, and while that is unset the phones offer no sign-in; a link to plain `http` is refused but for loopback and an emulator's host.
- A **device token** is `<account id>.<43 base64url characters>`, long-lived until that device signs out or the account goes;
  how the server finds and keeps it is `AccountStore`'s KDoc.

## The wire

JSON bodies, `Content-Type: application/json`; every request after sign-in carries `Authorization: Bearer <token>`.
`SyncWireTest` pins the requests a client sends.

- `POST /v1/auth/code` `{"email", "language"}` → `204`, the code mailed in German for `de`, English otherwise.
  `400` for no address, `429` past a limit, `503` when the mail did not go out.
- `POST /v1/auth/verify` `{"email", "code"}` → `200` `{"token", "email"}`; `401` for a wrong or expired code;
  `429` once five wrong codes voided every code the address had.
- `POST /v1/auth/link` → `200` `{"code", "expiresIn"}` (seconds).
- `POST /v1/auth/redeem` `{"code"}` → `200` `{"token", "email"}`; `401` for an unknown, used or expired code.
- `POST /v1/auth/signout` → `204`; this device's token stops working.
- `DELETE /v1/account` → `204`; the account, its document and every device's token are gone.
- `GET /v1/box` → `200` with the document and its `ETag`; `304` when `If-None-Match` names the current version; `404` when there is none yet.
- `PUT /v1/box` with the document and exactly one condition:
  `If-None-Match: *` to create (`201`), or `If-Match: <etag>` to replace the version read (`204`), either answer carrying the new `ETag`.
  `412` when the condition fails — another device wrote first: read, merge, push again.
  `428` without a condition, `413` past `SyncProtocol.MAX_DOCUMENT_BYTES`, `507` when the server is full.
- Any authenticated call: `401` for a token that does not count (signed out, account deleted or expired); any call `429` past a rate limit.
- `https://spross.net` may call it from a browser (CORS, `ETag` exposed); no other origin.

The document is the backup document in UTF-8 — every language's box under one `schemaVersion`,
exactly what an export writes (`BoxBackup`, fields in the KDoc on `StoreDocument`), deletion records included.

## A sync

`SyncClient` is the implementation both apps run, and the web app the one restatement (On the web):
read (with `If-None-Match` once it has a version), merge into the boxes held, push if the merge differs from what the server holds,
and on `412` read, merge and push again, up to four times.
The first sync after a sign-in reads with no version, and an account with no document yet gets this device's boxes.
A device that already holds the server's version and has changed nothing costs one `304`.
What a sync hands back goes through the store's import path, which merges it with the box as it stands by then,
so an answer given while a sync ran survives it.
Signing out or deleting the account keeps the box on every device; only the copy on the server goes.

## On the phones

Both apps run the same function from the Sync section in Settings, labelled beta:

- **Triggers**: the app coming to the foreground, the end of a review session, and "Sync now" — no timer, no push channel.
  A trigger is skipped while a sync runs, and while a session or a drill is on screen, since a merged result re-opens the box.
- A sync runs off the main thread on every stored box, the one on screen saved first;
  a merged result goes through the import path and re-opens the box where the learner is.
- **Errors stay quiet**: offline, busy, a server fault or a lost race leave only the last-synced time, and the next trigger retries;
  a token that no longer counts signs the device out, keeping its box; the rest each show their line in the section.
  Nothing opens a dialog on launch or from a background sync.
- The token is kept in the Keychain (this device only) or in preferences wrapped by an Android Keystore key;
  address, server, the last version agreed and its time beside the other settings.
- A device that never signed in makes no request at all.

## On the web

The web app (`web/app/`) runs the same step from the page with `fetch` (`sync.js`), since `SyncClient` blocks on its transport;
the merge is still `BoxMerge`, through the page's kern facade, and the document the same one the browser keeps.

- **Triggers** as on the phones: loading the page, the tab coming back, a round's end, and "Sync now"; skipped while a round is on screen.
- Signing in works from the first page too, before a pair is chosen, and the account's last-studied pair opens.
- `/signin` on the server's host redirects to the web app, which signs in with the code the browser carries in the fragment —
  a phone's QR scanned by a camera without the app.
- Token, address and the last version agreed live in `localStorage` beside the box document.
- It is served from the server's own host (`/app`), so it needs no CORS.

## Server

`server/` — Ktor on its CIO engine, files on disk, one container on poly1 behind the shared Caddy.
Its limits are the KDoc on `Limits`, each sized against one learner's devices syncing on every foreground and every session end;
a document's cap (`SyncProtocol.MAX_DOCUMENT_BYTES`) is ten times a heavy learner's box.
An idle account is deleted with its document: the boxes stay on the devices, and signing in again starts the account afresh from them.

No access log at the proxy, rate-limit buckets and pending codes in memory only, no client address written to disk.
The host is in Germany (Optitrust GmbH, Bamberg).

**Mail**: the SMTP settings `Mailer` reads go in `/srv/spross-sync/.env` on the host, which the container reads;
without `SMTP_HOST` the server runs in dev mode and writes every code to its log (`docker logs spross-sync`) instead of mailing it.

Deploy: `scripts/sync-deploy.sh` (`--help`), which builds, ships, restarts the one container and waits for its health check;
`--caddy` adds `server/deploy/Caddyfile.site` to the host's Caddyfile once, behind a dated backup and `caddy validate`.
The site is `spross-sync.polygon.gmbh`; a `sync.spross.net` block joins it once that name resolves to the host.
