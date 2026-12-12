"use strict";

// The You screen's Sync section and when a sync runs: on load, when the tab comes back, at a round's end, and on "Sync now".
// Uses app.js's app, screen, save and screens, all read when a sync runs.

/**
 * One sync, skipped while a round is on screen since a merged result re-opens the box under it;
 * what came in is saved and the screen drawn again. Returns the error's name, or null.
 */
async function sync() {
  if (!Sync.account || screen === "round") return null;
  const before = app.document();
  const error = await Sync.run(app);
  if (app.document() !== before) {
    save();
    if (screen === "home") showHome();
    if (screen === "box") showBox();
  }
  if (screen === "settings") syncPanel();
  return error;
}

const SYNC_ERRORS = {
  offline: "No connection to the server right now.",
  busy: "Too many tries. Please wait a few minutes.",
  server: "The server did not answer as expected. Please try again later.",
  conflict: "Another device kept syncing at the same moment. Please try again.",
  signedout: "This browser was signed out. Your progress here stays.",
  wrongcode: "That code is wrong or has expired.",
  toolarge: "Your progress has grown too large to sync.",
  newerapp: "Your account was synced by a newer Spross. Reload this page to update it.",
  unreadable: "Your account holds something that is not Spross progress.",
};

function syncPanel(error = null) {
  const account = Sync.account;
  $("sync-out").hidden = !!account;
  $("sync-in").hidden = !account;
  $("sync-error").textContent = error ? SYNC_ERRORS[error] ?? error : "";
  if (!account) return;
  $("sync-who").textContent = account.email;
  $("sync-when").textContent = account.at ? `Last synced ${new Date(account.at).toLocaleString()}` : "Not synced yet";
}

let syncEmail = null;

async function signedIn(failed) {
  if (failed) return syncPanel(failed);
  $("sync-code-form").hidden = true;
  $("sync-code").value = "";
  $("sync-link").value = "";
  const error = await sync();
  if (!profile) await openLastStudied();
  if (screen === "onboarding" && profile) return showHome();
  syncPanel(error);
}

$("sync-email").addEventListener("input", (e) => { $("sync-send").disabled = !Sync.email(e.target.value); });
$("sync-code").addEventListener("input", (e) => { $("sync-verify").disabled = !Sync.code(e.target.value); });
$("sync-email-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  syncEmail = Sync.email($("sync-email").value);
  if (!syncEmail) return;
  const error = await Sync.requestCode(syncEmail);
  syncPanel(error);
  if (error) return;
  $("sync-code-form").hidden = false;
  $("sync-code").focus();
});
$("sync-code-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const code = Sync.code($("sync-code").value);
  if (code) signedIn(await Sync.verify(syncEmail, code));
});
$("sync-link-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  signedIn(await Sync.redeem($("sync-link").value));
});
$("sync-now").addEventListener("click", async () => syncPanel(await sync()));
$("sync-show-link").addEventListener("click", async () => {
  const link = await Sync.linkCode();
  if (typeof link === "string") return syncPanel(link);
  const shown = $("sync-link-shown");
  shown.textContent = link.code;
  const note = document.createElement("small");
  note.textContent = `Type it in the other device's Sync section within ${Math.round(link.expiresIn / 60)} minutes.`;
  shown.append(note);
  shown.hidden = false;
});
$("sync-sign-out").addEventListener("click", async () => {
  await Sync.signOut();
  syncPanel();
});
$("sync-delete").addEventListener("click", async () => {
  if (!confirm("Delete your account and the progress kept on the server? Your progress in this browser and on your devices stays.")) return;
  syncPanel(await Sync.deleteAccount());
});
document.addEventListener("visibilitychange", () => document.visibilityState === "visible" && sync());
