"use strict";

// Sync: the email account of docs/sync.md, spoken from the page with fetch.
// It runs the apps' one sync step (read, merge with kern, push under If-Match, on 412 again);
// the merge is app.merge and the document app.document(), so the browser's copy and the account's are the same document.

const Sync = (() => {
  const Wire = globalThis.webapp.net.spross.web.WebSyncWire;
  const KEY = "spross.sync";
  const ATTEMPTS = 4;
  let account = JSON.parse(localStorage.getItem(KEY) ?? "null");
  let running = null;

  const keep = () => account ? localStorage.setItem(KEY, JSON.stringify(account)) : localStorage.removeItem(KEY);
  // The web app is served by the sync server itself, so its own origin stands in for an unset default.
  const base = () => account?.baseUrl ?? Wire.defaultBaseUrl ?? location.origin;

  /** FNV-1a over the document's text: tells an unchanged box from a changed one, here only. */
  function digest(text) {
    let h = 0x811c9dc5;
    for (let i = 0; i < text.length; i++) h = Math.imul(h ^ text.charCodeAt(i), 0x01000193) >>> 0;
    return `${h.toString(16)}:${text.length}`;
  }

  /** One request: the response, or null when the server did not answer. */
  async function send(method, url, { body, headers = {} } = {}) {
    try {
      const auth = account?.token ? { Authorization: `Bearer ${account.token}` } : {};
      const json = body === undefined ? {} : { "Content-Type": "application/json" };
      return await fetch(url, { method, headers: { ...auth, ...json, ...headers }, body, cache: "no-store" });
    } catch {
      return null;
    }
  }

  /** What a status means where the call has no more specific reading (SyncError in kern). */
  function failure(status) {
    if (status === 401) return "signedout";
    if (status === 413) return "toolarge";
    if (status === 429) return "busy";
    return "server";
  }

  async function signedIn(baseUrl, response) {
    if (!response) return "offline";
    if (response.status === 401) return "wrongcode";
    if (!response.ok) return failure(response.status);
    const { token, email } = await response.json();
    account = { baseUrl, email, token, mark: null, at: null };
    keep();
    return null;
  }

  // ---------- signing in ----------

  /** Mails a code to the address; null once the server took it. */
  async function requestCode(email) {
    const r = await send("POST", base() + Wire.codePath, { body: JSON.stringify({ email, language: "en" }) });
    return !r ? "offline" : r.ok ? null : failure(r.status);
  }

  async function verify(email, code) {
    const baseUrl = base();
    return signedIn(baseUrl, await send("POST", baseUrl + Wire.verifyPath, { body: JSON.stringify({ email, code }) }));
  }

  /** A code or link another device shows; null once signed in. */
  async function redeem(text) {
    const link = Wire.link(text);
    if (!link) return "wrongcode";
    const [baseUrl, code] = link;
    return signedIn(baseUrl, await send("POST", baseUrl + Wire.redeemPath, { body: JSON.stringify({ code }) }));
  }

  // ---------- a sync ----------

  /**
   * One sync of every box this browser holds: the error's name, or null once the server and this browser agree.
   * A token that no longer counts signs this browser out and keeps its box.
   */
  function run(app) {
    if (!account) return Promise.resolve(null);
    running ??= once(app).finally(() => { running = null; });
    return running;
  }

  async function once(app) {
    const url = base() + Wire.boxPath;
    let known = account.mark;
    for (let attempt = 0; attempt < ATTEMPTS; attempt++) {
      const read = await send("GET", url, { headers: known ? { "If-None-Match": known.etag } : {} });
      if (!read) return "offline";
      const held = app.document();
      let push;
      if (read.status === 304) {
        if (!known) return "server";
        if (!held || digest(held) === known.digest) return agreed(known);
        push = { document: held, condition: { "If-Match": known.etag } };
      } else if (read.ok) {
        const etag = read.headers.get("ETag");
        if (!etag) return "server";
        const remote = await read.text();
        try {
          app.merge(remote);
        } catch {
          return (JSON.parse(remote)?.schemaVersion ?? 0) > Wire.schemaVersion ? "newerapp" : "unreadable";
        }
        const merged = app.document();
        if (merged === remote) return agreed({ etag, digest: digest(merged) });
        push = { document: merged, condition: { "If-Match": etag } };
      } else if (read.status === 404) {
        if (!held) return agreed(null);
        push = { document: held, condition: { "If-None-Match": "*" } };
      } else {
        return signOutOn(failure(read.status));
      }
      if (new TextEncoder().encode(push.document).length > Wire.maxDocumentBytes) return "toolarge";
      const wrote = await send("PUT", url, { body: push.document, headers: push.condition });
      if (!wrote) return "offline";
      if (wrote.ok) {
        const etag = wrote.headers.get("ETag");
        return etag ? agreed({ etag, digest: digest(push.document) }) : "server";
      }
      // why: another browser or phone pushed between this read and this write — read it in, try again.
      if (wrote.status === 412) { known = null; continue; }
      return signOutOn(failure(wrote.status));
    }
    return "conflict";
  }

  function agreed(mark) {
    account.mark = mark;
    account.at = Date.now();
    keep();
    return null;
  }

  function signOutOn(error) {
    if (error === "signedout") forget();
    return error;
  }

  function forget() {
    account = null;
    keep();
  }

  // ---------- a signed-in browser ----------

  /** A code another device signs in with: `{code, link, expiresIn}`, or the error's name. */
  async function linkCode() {
    const r = await send("POST", base() + Wire.linkPath, { body: "{}" });
    if (!r) return "offline";
    if (!r.ok) return signOutOn(failure(r.status));
    const { code, expiresIn } = await r.json();
    return { code: Wire.grouped(code), link: Wire.linkOf(base(), code), expiresIn };
  }

  /** Revokes this browser's token; the browser forgets the account whatever the server says, and keeps its box. */
  async function signOut() {
    await send("POST", base() + Wire.signOutPath, { body: "{}" });
    forget();
  }

  /** The account, its document and every device's token off the server; every box stays where it is. */
  async function deleteAccount() {
    const r = await send("DELETE", base() + Wire.accountPath);
    if (!r) return "offline";
    if (!r.ok && r.status !== 401) return failure(r.status);
    forget();
    return null;
  }

  return {
    get account() { return account; },
    email: (text) => Wire.email(text),
    code: (text) => Wire.code(text),
    requestCode, verify, redeem, run, linkCode, signOut, deleteAccount,
  };
})();
