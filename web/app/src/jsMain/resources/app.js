"use strict";

// The web app's screens around kern (WebApp): onboarding, Today, the Box, the round's ends, You.
// Progress is the BoxBackup document in localStorage, written after every change from the first answer on.

const { WebApp } = globalThis.webapp.net.spross.web;
const $ = (id) => document.getElementById(id);
const now = () => Date.now();
// why: kotlinx-datetime in the browser knows no zone by name without a 200 KB tz database;
// "SYSTEM" is the browser's own zone, offsets and daylight saving included — the day the learner lives in.
const tz = "SYSTEM";

const STORE = { document: "spross.document", profile: "spross.profile" };
const APPS = {
  ios: "https://apps.apple.com/app/id6810577722",
  android: "https://github.com/polygongmbh/spross/releases/latest",
};
const SCREENS = ["onboarding", "home", "box", "round", "done", "settings"];

let pack = null;
let manifests = {};
let app = null;
let profile = JSON.parse(localStorage.getItem(STORE.profile) ?? "null");

// ---------- loading and keeping ----------

async function boot() {
  pack = await (await fetch("catalog.json")).json();
  for (const a of document.querySelectorAll(".app-ios")) a.href = APPS.ios;
  for (const a of document.querySelectorAll(".app-android")) a.href = APPS.android;
  if (profile) await openPair(profile.source, profile.target, localStorage.getItem(STORE.document));
  else app = make(localStorage.getItem(STORE.document));
  // why: a QR from a phone's Sync section opens <server>/signin#CODE, which the host sends here with the code.
  const code = location.hash.slice(1);
  if (code) {
    history.replaceState(null, "", location.pathname);
    if (!Sync.account) await Sync.redeem(code);
  }
  if (Sync.account) await sync();
  $("loading").hidden = true;
  if (!profile) await openLastStudied();
  profile ? showHome() : showOnboarding();
}

/** A browser that signed in before choosing a pair opens the one its account was answered in last. */
async function openLastStudied() {
  const target = app.lastStudied();
  const source = target && app.storedSource(target);
  if (source) await openPair(source, target, app.document());
}

function make(doc) {
  return new WebApp((path) => pack[path] ?? manifests[path] ?? null, doc, tz, Sound.voiceLangs());
}

/** The pair's recordings need its two manifests in the catalog, so the app is made again around them. */
async function openPair(source, target, doc) {
  manifests = {};
  for (const lang of [source, target]) {
    const path = `audio/${lang}/manifest.json`;
    const r = await fetch(`catalog/${path}`);
    if (r.ok) manifests[path] = await r.text();
  }
  app = make(doc);
  app.open(source, target);
  profile = { source, target };
  localStorage.setItem(STORE.profile, JSON.stringify(profile));
  save();
}

function save() {
  const doc = app.document();
  if (doc) localStorage.setItem(STORE.document, doc);
}

let screen = null;

function show(id) {
  screen = id;
  for (const s of SCREENS) $(s).hidden = s !== id;
  $("nav").hidden = !profile || id === "onboarding" || id === "round";
  for (const b of $("nav").children) b.setAttribute("aria-current", String(b.dataset.screen === id));
  window.scrollTo(0, 0);
}

// ---------- onboarding ----------

const pick = { source: null, target: null };

function showOnboarding() {
  const pages = Object.fromEntries(app.onboardingPages().map((p) => p.split(" ")));
  document.querySelector("#page-languages .hero").textContent = pages.languages;
  document.querySelector("#page-tour .hero").textContent = pages.tour;
  pick.source = profile?.source ?? app.defaultSource(navigator.language);
  pick.target = profile?.target ?? app.firstTarget(pick.source);
  tour();
  pickers();
  $("page-languages").hidden = false;
  $("page-tour").hidden = true;
  $("sign-in-first").hidden = !!Sync.account;
  show("onboarding");
}

function pickers() {
  tiles($("sources"), app.sources(), pick.source, (code) => apply(app.pickSource(pick.source, pick.target, code)));
  tiles($("targets"), app.targets(pick.source, pick.target), pick.target, (code) => apply(app.pickTarget(pick.source, pick.target, code)));
  $("to-tour").disabled = !pick.target;
}

function apply([source, target]) {
  pick.source = source;
  pick.target = target;
  pickers();
}

function tiles(host, languages, picked, onPick) {
  host.replaceChildren();
  for (const l of languages) {
    const b = document.createElement("button");
    b.type = "button";
    b.className = "tile";
    b.textContent = l.label;
    if (l.subtitle) {
      const sub = document.createElement("small");
      sub.className = "subtitle";
      sub.textContent = l.subtitle;
      b.append(sub);
    }
    b.setAttribute("aria-pressed", String(l.code === picked));
    b.addEventListener("click", () => onPick(l.code));
    host.append(b);
  }
}

// The meadow (drills) is the apps' alone; its stop points there instead.
const TOUR = {
  home: "Start today's round from Today. It holds what is due, and a few new words.",
  box: "Choose what you learn in your Orchard: tap the plus beside an area, like food or animals, and its words come next. Pick nothing and Spross starts with everyday words.",
  meadow: "Numbers, letters, dates and whole sentences are practiced in the app, on your phone.",
};

function tour() {
  const host = $("tour");
  host.replaceChildren();
  for (const stop of app.tourStops()) {
    const [name, emoji] = stop.split(" ");
    const li = document.createElement("li");
    li.textContent = `${emoji} ${TOUR[name]}`;
    host.append(li);
  }
}

async function finishOnboarding() {
  $("start").disabled = true;
  await openPair(pick.source, pick.target, app.document());
  $("start").disabled = false;
  startRound(false);
}

// ---------- Today ----------

function showHome() {
  const h = app.home(now());
  $("home-title").textContent = "Today";
  const parts = [];
  if (h.reviews) parts.push(`${h.reviews} ${h.reviews === 1 ? "review" : "reviews"}`);
  if (h.newCards) parts.push(`${h.newCards} ${h.newCards === 1 ? "newbie" : "newbies"}`);
  $("home-headline").textContent = h.kind === "nothing" ? "Nothing's due right now" : "Today's round";
  $("home-parts").textContent = parts.join(" · ");
  const b = $("home-round");
  b.hidden = h.kind === "nothing" && !h.canPracticeMore;
  b.textContent = h.kind === "nothing" ? "Keep practicing" : "Start";
  b.onclick = () => startRound(h.kind === "nothing");
  $("home-streak").textContent = h.streak > 0 ? `🔥 ${h.streak} ${h.streak === 1 ? "day" : "days"} in a row` : "";
  show("home");
}

function startRound(extra) {
  const round = app.round(now(), extra);
  if (!round) return showHome();
  show("round");
  Round.start(round, { booked: save, done: showDone });
}

function showDone(round) {
  save();
  const words = { introduced: "sown", reviewed: "reviewed", settled: "settled" };
  $("done-parts").textContent = round.summary().map((p) => {
    const [kind, count] = p.split(" ");
    return `${count} ${words[kind]}`;
  }).join(" · ");
  $("done-more").hidden = !app.home(now()).canPracticeMore;
  show("done");
  sync();
}

// ---------- You ----------

function showSettings() {
  const names = Object.fromEntries(app.sources().map((l) => [l.code, l.label]));
  $("pair-line").textContent = `${names[profile.source] ?? profile.source} → ${names[profile.target] ?? profile.target}`;
  $("credits").hidden = true;
  $("sync-pane").append($("sync"));
  $("sync-link-shown").hidden = true;
  syncPanel();
  show("settings");
}

function download() {
  const a = document.createElement("a");
  const doc = app.document();
  if (!doc) return alert("Nothing to save yet: answer a few words first.");
  a.href = URL.createObjectURL(new Blob([doc], { type: "application/json" }));
  a.download = `Spross-${new Date().toISOString().slice(0, 10)}.json`;
  a.click();
}

async function importFile(file, firstRun) {
  try {
    const text = await file.text();
    if (!firstRun && !confirm("Combine your progress with the one in this backup?")) return;
    app.merge(text);
    save();
    if (firstRun) {
      // why: a backup opens the pair it was last studied in, as a restore onto a new phone does.
      const target = app.lastStudied();
      if (target) apply([app.storedSource(target) ?? pick.source, target]);
      return;
    }
    showSettings();
  } catch {
    alert("This file is not a Spross backup, or cannot be read.");
  }
}

function credits() {
  const host = $("credits");
  host.replaceChildren();
  for (const c of app.credits()) {
    const block = document.createElement("details");
    const summary = document.createElement("summary");
    summary.textContent = `${c.author} · ${c.license} · ${c.files.length} ${c.files.length === 1 ? "recording" : "recordings"} (${c.language})`;
    block.append(summary);
    if (c.licenseUrl) {
      const deed = document.createElement("a");
      deed.href = c.licenseUrl;
      deed.textContent = "License";
      deed.target = "_blank";
      block.append(deed);
    }
    const list = document.createElement("ul");
    for (const f of c.files) {
      const li = document.createElement("li");
      const a = document.createElement("a");
      a.href = f.pageUrl;
      a.target = "_blank";
      a.rel = "noopener";
      a.textContent = f.label;
      li.append(a);
      list.append(li);
    }
    block.append(list);
    host.append(block);
  }
  host.hidden = false;
}

// ---------- wiring ----------

$("to-tour").addEventListener("click", () => { $("page-languages").hidden = true; $("page-tour").hidden = false; });
$("tour-back").addEventListener("click", () => { $("page-languages").hidden = false; $("page-tour").hidden = true; });
$("start").addEventListener("click", finishOnboarding);
// why: one Sync section, shown where it is asked for — here before a pair is chosen, else under You.
$("sign-in-first").addEventListener("click", () => { $("sync-first").append($("sync")); syncPanel(); });
$("import-first").addEventListener("change", (e) => e.target.files[0] && importFile(e.target.files[0], true));
$("import").addEventListener("change", (e) => e.target.files[0] && importFile(e.target.files[0], false));
$("export").addEventListener("click", download);
$("change-pair").addEventListener("click", showOnboarding);
$("show-credits").addEventListener("click", credits);
$("round-close").addEventListener("click", () => { save(); showHome(); });
$("done-home").addEventListener("click", showHome);
$("done-more").addEventListener("click", () => startRound(true));
for (const b of $("nav").children) {
  b.addEventListener("click", () => ({ home: showHome, box: showBox, settings: showSettings })[b.dataset.screen]());
}

boot();
