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
  $("loading").hidden = true;
  if (profile) {
    await openPair(profile.source, profile.target, localStorage.getItem(STORE.document));
    showHome();
  } else {
    app = make(localStorage.getItem(STORE.document));
    showOnboarding();
  }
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

function show(id) {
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
  Sync.run(app);
}

// ---------- the Box ----------

const openAreas = new Set();
let openGroups = null;

function showBox() {
  const groups = app.shelves(now(), "Your own words", null);
  openGroups ??= new Set(groups.filter((g) => g.opensFirst).map((g) => g.id));
  const host = $("shelves");
  host.replaceChildren();
  for (const g of groups) {
    const details = document.createElement("details");
    details.open = openGroups.has(g.id);
    details.addEventListener("toggle", () => details.open ? openGroups.add(g.id) : openGroups.delete(g.id));
    const summary = document.createElement("summary");
    summary.textContent = `${g.title} ${details.open ? "" : g.emojis}`;
    details.append(summary);
    for (const s of g.areas) details.append(shelf(s));
    host.append(details);
  }
  show("box");
}

function shelf(s) {
  const el = document.createElement("article");
  el.className = "panel shelf";
  const head = document.createElement("div");
  head.className = "shelf-head";
  const name = document.createElement("button");
  name.type = "button";
  name.className = "shelf-name";
  name.setAttribute("aria-expanded", String(openAreas.has(s.area)));
  name.innerHTML = `<span class="emoji"></span><span><strong></strong><small></small></span>`;
  name.querySelector(".emoji").textContent = s.emoji;
  name.querySelector("strong").textContent = s.title;
  name.querySelector("small").textContent =
    s.control === "settled" ? "all settled" : [s.subtitle, s.total ? `${s.settled} of ${s.total} settled` : null, s.queued ? `${s.queued} sown` : null].filter(Boolean).join(" · ");
  name.addEventListener("click", () => {
    openAreas.has(s.area) ? openAreas.delete(s.area) : openAreas.add(s.area);
    showBox();
  });
  head.append(name, control(s));
  el.append(head);
  if (openAreas.has(s.area)) el.append(rows(s.area));
  return el;
}

function control(s) {
  if (s.control === "queue" || s.control === "unqueue") {
    const b = document.createElement("button");
    b.type = "button";
    b.className = "round-button";
    b.textContent = s.control === "queue" ? "+" : "−";
    b.setAttribute("aria-label", `${s.control === "queue" ? "Sow" : "Unsow"} the words from ${s.title}`);
    b.addEventListener("click", () => {
      s.control === "queue" ? app.queueArea(s.area) : app.unqueueArea(s.area);
      save();
      showBox();
    });
    return b;
  }
  const mark = document.createElement("span");
  mark.className = "mark";
  mark.textContent = s.control === "settled" ? "🌳" : "✓";
  mark.setAttribute("aria-hidden", "true");
  return mark;
}

const STATES = { suspended: "Paused", queued: "Sown", fresh: "fresh", growing: "growing", settled: "settled", lapsed: "slipped" };

function rows(area) {
  const list = document.createElement("ul");
  list.className = "rows";
  for (const c of app.shelfCards(area)) {
    const li = document.createElement("li");
    const word = document.createElement("button");
    word.type = "button";
    word.className = "row-word";
    word.innerHTML = `<span class="emoji"></span><span><strong></strong><small></small></span>`;
    word.querySelector(".emoji").textContent = c.emoji ?? "";
    word.querySelector("strong").textContent = c.article ? `${c.article} ${c.target}` : c.target;
    word.querySelector("strong").lang = profile.target;
    word.querySelector("small").textContent = c.source;
    word.addEventListener("click", () => Sound.say(app.sayCard(c.id)));
    li.append(word);
    const state = document.createElement("span");
    state.className = `state ${c.state}`;
    state.textContent = STATES[c.state] ?? "";
    li.append(state);
    const act = (label, fn) => {
      const b = document.createElement("button");
      b.type = "button";
      b.className = "quiet small";
      b.textContent = label;
      b.addEventListener("click", () => { fn(); save(); showBox(); });
      li.append(b);
    };
    if (c.state === "queued") act("Unsow", () => app.unqueueCard(c.id));
    if (c.state === "suspended") act("Wake", () => app.setSuspended(c.id, false, now()));
    if (STATES[c.state] && !["queued", "suspended"].includes(c.state)) act("Stop asking", () => app.setSuspended(c.id, true, now()));
    list.append(li);
  }
  return list;
}

// ---------- You ----------

function showSettings() {
  const names = Object.fromEntries(app.sources().map((l) => [l.code, l.label]));
  $("pair-line").textContent = `${names[profile.source] ?? profile.source} → ${names[profile.target] ?? profile.target}`;
  $("credits").hidden = true;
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
