"use strict";

// The sign-in seam. Sync is the email account being built in kern and server/ (docs/sync.md once it lands):
// nothing here talks to a server yet, and the page keeps working on the browser's own copy until it does.
//
// TODO(sync): once the email account is on main —
//   1. signIn(email): ask the server to mail a one-time code; verify(email, code): trade it for a device token,
//      kept in localStorage beside the document. A second device's QR is the same token handover.
//   2. run(app): the one sync step the phones run (read with If-None-Match, merge, push with If-Match,
//      on 412 read-merge-push again). Prefer kern's own sync client compiled into this bundle, its transport
//      handed in as fetch, over restating the loop here; merging is app.merge(remote) either way, and what is pushed
//      is app.document() — the same BoxBackup document this page already keeps.
//   3. Run it on load, when the tab comes back to the foreground, and at each round's end.
//   4. The app and the API share an origin on poly1 (/app beside /v1), so no CORS until they part.

const Sync = {
  available: false,
  async signIn(_email) { throw new Error("sync is not available yet"); },
  async verify(_email, _code) { throw new Error("sync is not available yet"); },
  async run(_app) {},
};
