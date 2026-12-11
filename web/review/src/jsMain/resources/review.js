"use strict";

// Prototype: the day's review round over one box, every rule kern's (WebReview).
// Served from the repo root (docs/plans/web-companion.md), so the catalog's recordings
// and the app's chimes are read where they live rather than copied.
const SOURCE = "en";
const TARGET = "fr";
const CATALOG_ROOT = "/catalog/";
const SOUNDS = "/App/Resources/Sounds/";
const BOX_KEY = "spross-review-box";

const WebReview = globalThis.review.net.spross.web.review.WebReview;
const $ = (id) => document.getElementById(id);
const now = () => Date.now();
const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;

let pack = null;
let review = null;
let beat = null;
let said = { prompt: null, answer: null };

// ---------- loading ----------

async function boot() {
  pack = await (await fetch(`pack-${SOURCE}-${TARGET}.json`)).json();
  const box = localStorage.getItem(BOX_KEY) ?? (await (await fetch("sample-box.json")).text());
  open(box);
}

function voiceLangs() {
  const voices = globalThis.speechSynthesis?.getVoices() ?? [];
  return [...new Set(voices.map((v) => v.lang.slice(0, 2)))];
}

function open(boxJson) {
  const t0 = performance.now();
  review = new WebReview((path) => pack[path] ?? null, boxJson, SOURCE, TARGET, tz, voiceLangs());
  globalThis.__openMs = Math.round(performance.now() - t0);
  localStorage.setItem(BOX_KEY, boxJson);
  showHome();
}

function showHome() {
  const due = review.dueCount(now());
  $("box-line").textContent = `English → French · ${due} ${due === 1 ? "word" : "words"} due`;
  show("home");
}

function show(id) {
  for (const s of ["home", "turn", "done"]) $(s).hidden = s !== id;
}

// ---------- the turn ----------

function start() {
  if (!review.start(now())) {
    $("box-line").textContent = "Nothing to review right now.";
    return;
  }
  show("turn");
  render();
  $("field").focus();
}

function dispatch(effects) {
  if (effects.cancelBeat && beat) { clearTimeout(beat); beat = null; }
  if (effects.beatMs > 0) {
    clearTimeout(beat);
    beat = setTimeout(() => { beat = null; dispatch(review.beatElapsed(now())); }, effects.beatMs);
  }
  if (effects.tone) chime(effects.tone);
  if (effects.primeField != null) $("field").value = effects.primeField;
  if (effects.releaseFocus) $("field").blur();
  if (effects.saved) localStorage.setItem(BOX_KEY, review.exportBackup());
  if (effects.rating) $("field").value = "";
  if (effects.finished) return finish();
  render();
}

function render() {
  const t = review.view();
  if (!t) return finish();
  globalThis.__turn = t; // the headless check reads the card it is answering

  segments(t);
  $("position").textContent = `${t.position} of ${t.total}`;
  const showEmoji = t.emoji && (t.emojiCue === "upfront" || t.opens);
  $("emoji").textContent = showEmoji ? t.emoji : "";
  side($("prompt"), t.prompt);
  $("replay").hidden = t.prompt.form !== "sound";
  $("answer").hidden = !t.opens;
  if (t.opens) side($("answer"), t.answer);
  $("correction").hidden = !t.correction;
  $("correction").textContent = t.correction ?? "";
  closing(t);
  field(t);
  controls(t);
  read(t);
}

function segments(t) {
  const host = $("segments");
  host.replaceChildren();
  const done = review.segments();
  for (let i = 0; i < t.total; i++) {
    const s = document.createElement("span");
    if (done[i]) s.className = done[i];
    host.append(s);
  }
}

function side(el, s) {
  el.replaceChildren();
  el.lang = s.lang ?? "";
  if (s.form === "sound" && !s.text) { el.textContent = "🔊"; return; }
  if (s.article) {
    const a = document.createElement("span");
    a.className = `article ${s.gender ?? ""}`;
    a.textContent = s.article;
    el.append(a);
  }
  el.append(s.text ?? "");
}

function closing(t) {
  const dl = $("closing");
  dl.replaceChildren();
  const rows = [];
  if (t.opens && t.plural) rows.push(["plural", t.plural === "=" ? "same as singular" : t.plural === "only" ? "plural only" : t.plural]);
  if (t.opens && t.alternates.length) rows.push(["also", t.alternates.join(", ")]);
  if (t.opens && t.note) rows.push(["note", t.note]);
  if (t.opens && t.otherWord) rows.push(["you wrote", t.otherWord]);
  for (const [k, v] of rows) {
    const dt = document.createElement("dt"); dt.textContent = k;
    const dd = document.createElement("dd"); dd.textContent = v;
    dl.append(dt, dd);
  }
  dl.hidden = rows.length === 0;
}

function field(t) {
  const f = $("field");
  const typed = t.slot === "typed" || t.slot === "writeOut";
  f.hidden = !typed;
  f.className = t.fieldFeedback;
  f.lang = t.slotLang ?? "";
  f.placeholder = t.slot === "writeOut" ? "Write it out once" : t.slotLang === TARGET ? "In French" : "In English";
}

function button(label, onClick, primary = false) {
  const b = document.createElement("button");
  b.type = "button";
  b.className = primary ? "primary" : "quiet";
  b.textContent = label;
  b.addEventListener("click", () => { onClick(); $("field").focus(); });
  return b;
}

function controls(t) {
  const host = $("controls");
  host.replaceChildren();
  if (t.slot === "selfGrade") {
    host.append(
      button("Didn't know", () => dispatch(review.selfGrade("unknown", now()))),
      button("Tough", () => dispatch(review.selfGrade("tough", now()))),
      button("Knew it", () => dispatch(review.selfGrade("knew", now())), true),
    );
  }
  if (t.primary === "reveal") host.append(button("Show", () => dispatch(review.reveal(now())), true));
  if (t.primary === "submit") host.append(button("Check", submit, true));
  if (t.confirm === "always") host.append(button("Continue", () => dispatch(review.confirm(now())), true));
  if (t.giveUp === "next") host.append(button("Next", () => dispatch(review.giveUp(now())), true));
  if (t.giveUp === "skip") {
    host.append(button("Skip", () => dispatch(t.slot === "writeOut" ? review.skipCopy(now()) : review.giveUp(now()))));
  }
  if (t.cantListen) host.append(button("Can't listen now", () => dispatch(review.showPromptText(now()))));
}

function submit() {
  const t = review.view();
  const text = $("field").value;
  dispatch(t.slot === "writeOut" ? review.copySubmit(text, now()) : review.submit(text, now()));
}

function finish() {
  const done = review.segments();
  const right = done.filter((s) => s === "right").length;
  $("done-line").textContent = `${done.length} answered, ${right} right first time.`;
  show("done");
}

// ---------- sound ----------

const CHIMES = Object.fromEntries(
  ["correct", "almost", "wrong", "reveal"].map((n) => [n, new Audio(`${SOUNDS}${n}.wav`)]),
);

function chime(name) {
  const a = CHIMES[name];
  if (!a) return;
  a.currentTime = 0;
  a.play().catch(() => {});
}

/** Each side is said once per card, from the moment kern hands it over (`Reading`). */
function read(t) {
  if (t.promptSaying && said.prompt !== t.key) { said.prompt = t.key; say(t.promptSaying); }
  if (t.answerSaying && said.answer !== t.key) { said.answer = t.key; setTimeout(() => say(t.answerSaying), 300); }
}

function say(s) {
  if (s.recordingPath) {
    const a = new Audio(CATALOG_ROOT + s.recordingPath);
    a.currentTime = s.leadMs / 1000;
    if (s.endMs > 0) a.addEventListener("timeupdate", () => { if (a.currentTime * 1000 >= s.endMs) a.pause(); });
    globalThis.__lastSaid = s.recordingPath;
    a.play().catch(() => {});
    return;
  }
  if (!globalThis.speechSynthesis) return;
  const u = new SpeechSynthesisUtterance(s.utterance);
  u.lang = s.lang;
  globalThis.__lastSaid = `voice:${s.utterance}`;
  speechSynthesis.speak(u);
}

// ---------- wiring ----------

$("start").addEventListener("click", start);
$("replay").addEventListener("click", () => { const t = review.view(); if (t?.promptSaying) say(t.promptSaying); });
$("field-form").addEventListener("submit", (e) => { e.preventDefault(); submit(); });
$("field").addEventListener("input", (e) => {
  const t = review.view();
  if (t && (t.slot === "typed" || t.slot === "writeOut")) dispatch(review.input(e.target.value, now()));
});
const download = () => {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([review.exportBackup()], { type: "application/json" }));
  a.download = `Spross-${TARGET}-web.json`;
  a.click();
};
$("download").addEventListener("click", download);
$("download-2").addEventListener("click", download);
$("home-again").addEventListener("click", showHome);
$("open-file").addEventListener("change", async (e) => {
  const file = e.target.files[0];
  if (file) open(await file.text());
});

boot();
