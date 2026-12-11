# Sync — pairing, the blob, the wire and the server
One learner's boxes on several devices through a server that cannot read them: what a client in any language implements, the server's limits, and how it is deployed.
Neighbors: the document the blob carries and the merge every sync runs `snapshots.md`, the client and its errors in KDoc (`kern/src/appMain/…/sync`), the server in KDoc (`server/`).

The server keeps one sealed blob per learner and the version it is at.
It never merges and cannot read: the devices hold the key, merge with `BoxMerge`, and push the result.
No email, no password, no account — a pairing is a random secret and the server it names.

## Pairing

- The **secret** is 16 random bytes; everything else derives from it by HKDF-SHA256 (RFC 5869) with an empty salt
  and an ASCII label as `info`:
  - document id: `spross-sync/1 id`, 16 bytes, written as 32 lowercase hex characters;
  - write token: `spross-sync/1 auth`, 32 bytes, written as base64url without padding (43 characters);
  - key: `spross-sync/1 key`, 32 bytes, AES-256-GCM.
  The server is handed the id and the token, never the secret, so it can tell writers apart and cannot derive the key.
- The **code** is the secret in Crockford base32 (26 symbols, the last carrying 3 bits, zero-padded),
  then one Luhn mod 32 check symbol; read case-insensitively, `O` as `0`, `I` and `L` as `1`, dashes and spaces ignored.
  It is shown in groups of four.
- The **link** is `<server>/pair#<code>`: the QR's content and what a copy carries.
  The fragment never reaches a server; `/pair` itself only tells a browser to scan the code from the app.
  A bare code pairs against the default server (`SyncProtocol.DEFAULT_BASE_URL`);
  a paired device keeps the server its link named, so the default can move without stranding anyone.
  A link to plain `http` is refused but for loopback and an emulator's host.

## The blob

`0x01 ‖ nonce (12 bytes) ‖ ciphertext ‖ tag (16 bytes)`:
AES-256-GCM under the derived key, a random nonce per write,
the document id's 32 ASCII characters as additional data.
WebCrypto opens it with `decrypt({name: "AES-GCM", iv: nonce, additionalData: id}, key, ciphertext‖tag)`.
The plaintext is the backup document in UTF-8 — every language's box under one `schemaVersion`,
exactly what an export writes (`BoxBackup`, fields in the KDoc on `StoreDocument`).
`SyncFormatTest` reads a blob back with nothing but the JDK's primitives and pins this layout.

## The wire

One resource, `<server>/v1/boxes/<id>`, every request carrying `Authorization: Bearer <token>`.

- `GET` → `200` with the blob and its `ETag`; `304` when `If-None-Match` names the current version; `404` when there is none.
- `PUT` with the blob as `application/octet-stream`, and exactly one condition:
  `If-None-Match: *` to create (`201`), or `If-Match: <etag>` to replace the version read (`204`).
  Either answer carries the new `ETag`.
  `412` when the condition fails — another device wrote first: read, merge, push again.
  `428` without a condition, `413` past `SyncProtocol.MAX_DOCUMENT_BYTES`, `507` when the server is full.
- `DELETE` → `204`; the document is gone for every device paired to it.
- Any: `401` without a well-formed token, `403` with the wrong one, `429` past a rate limit.
- The first write fixes which token owns the id; the server keeps only that token's SHA-256.
- `https://spross.net` may call it from a browser (CORS, `ETag` exposed); no other origin.

## A sync

`SyncClient` is the one implementation, run by both apps:
read (with `If-None-Match` once it has a version), merge into the boxes held, push if the merge differs from what the server holds,
and on `412` read, merge and push again, up to four times.
A device that already holds the server's version and has changed nothing costs one `304`.
What a sync hands back goes through the store's import path, which merges it with the box as it stands by then,
so an answer given while a sync ran survives it.

## Server

`server/` — Ktor on its CIO engine, files on disk, one container on poly1 behind the shared Caddy.
Limits, each sized against a learner's devices syncing on every foreground and every session end
(`Limits`, `SyncProtocol.MAX_DOCUMENT_BYTES`):

- a blob of at most 4 MiB — a heavy learner's box is a tenth of that;
- per client address, a burst of 60 requests, then one every 5 s;
- per document, a burst of 30 writes, then one a minute;
- per client address, 10 new documents, then one every 6 minutes;
- new documents refused once all blobs together pass 2 GiB, while existing ones keep syncing;
- **retention**: a document no device has read or written for 180 days is deleted.
  The boxes stay on the devices; only the sync is lost, and a new pairing starts it again.

Nothing names a learner: no access log at the proxy, rate-limit buckets in memory only, no address written to disk.
The host is in Germany (Optitrust GmbH, Bamberg).

Deploy: `scripts/sync-deploy.sh` (`--help`), which builds, ships, restarts the one container and waits for its health check;
`--caddy` adds `server/deploy/Caddyfile.site` to the host's Caddyfile once, behind a dated backup and `caddy validate`.
The site is `spross-sync.polygon.gmbh`; a `sync.spross.net` block joins it once that name resolves to the host.
