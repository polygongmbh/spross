"use strict";

// The round screen: draws kern's card (WebTurn) or board (WebBoard) and hands every intent back.
// Nothing here decides what an answer is worth; it arms the timers kern asks for and words the controls.

const Round = (() => {
  const $ = (id) => document.getElementById(id);
  const now = () => Date.now();
  let round = null;
  let onBooked = () => {};
  let onDone = () => {};
  let beat = null;
  let pause = null;
  let said = { prompt: null, answer: null };

  function start(r, { booked, done }) {
    round = r;
    onBooked = booked;
    onDone = done;
    said = { prompt: null, answer: null };
    render();
  }

  function dispatch(effects) {
    if (effects.cancelBeat && beat) { clearTimeout(beat); beat = null; }
    if (effects.beatMs > 0) {
      clearTimeout(beat);
      beat = setTimeout(() => { beat = null; dispatch(round.beatElapsed(now())); }, effects.beatMs);
    }
    if (effects.tone) Sound.chime(effects.tone);
    if (effects.primeField != null) $("field").value = effects.primeField;
    if (effects.releaseFocus) $("field").blur();
    if (effects.booked) {
      $("field").value = "";
      onBooked();
    }
    render();
  }

  function render() {
    const step = round.step();
    if (step === "done") return onDone(round);
    segments();
    $("turn").hidden = step !== "card";
    $("pairs").hidden = step !== "board";
    if (step === "card") card(round.card());
    else board(round.board());
  }

  function segments() {
    const host = $("segments");
    host.replaceChildren();
    const done = round.segments();
    for (let i = 0; i < round.total(); i++) {
      const s = document.createElement("span");
      if (done[i]) s.className = done[i];
      host.append(s);
    }
  }

  // ---------- a card ----------

  function card(t) {
    globalThis.__turn = t; // the headless walk reads the card it answers
    const showEmoji = t.emoji && (t.emojiCue === "upfront" || t.opens);
    $("emoji").textContent = showEmoji ? t.emoji : "";
    side($("prompt"), t.prompt);
    $("replay").hidden = t.prompt.form !== "sound";
    $("answer").hidden = !t.opens;
    if (t.opens) side($("answer"), t.answer);
    $("correction").hidden = !t.correction;
    $("correction").textContent = t.correction ? `Almost! Correct spelling: ${t.correction}` : "";
    closing(t);
    field(t);
    options(t);
    controls(t);
    read(t);
    if (t.held && pause?.key !== t.key) {
      clearTimeout(pause?.timer);
      pause = { key: t.key, timer: setTimeout(() => dispatch(round.showOptions(now())), t.recallPauseMs) };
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
      el.append(a, " ");
    }
    el.append(s.text ?? "");
  }

  function closing(t) {
    const dl = $("closing");
    dl.replaceChildren();
    const rows = [];
    if (t.opens && t.plural) rows.push(["pl.", t.plural === "=" ? "= sg." : t.plural === "only" ? "pl. only" : t.plural]);
    if (t.opens && t.alternates.length) rows.push(["also", t.alternates.join(", ")]);
    if (t.opens && t.note) rows.push(["", t.note]);
    if (t.opens && t.otherWord) rows.push(["you wrote", t.otherWord]);
    for (const [k, v] of rows) {
      const dt = document.createElement("dt"); dt.textContent = k;
      const dd = document.createElement("dd"); dd.textContent = v;
      dl.append(dt, dd);
    }
    dl.hidden = rows.length === 0;
  }

  const LANGUAGE_NAMES = new Intl.DisplayNames(["en"], { type: "language" });

  function field(t) {
    const f = $("field");
    const typed = t.slot === "typed" || t.slot === "writeout";
    const shown = !f.hidden;
    f.hidden = !typed;
    f.className = t.fieldFeedback;
    f.lang = t.slotLang ?? "";
    const lang = t.slotLang ? LANGUAGE_NAMES.of(t.slotLang) : "";
    f.placeholder = t.slot === "writeout" ? `Write it once in ${lang} …` : `In ${lang} …`;
    if (typed && !shown) f.focus();
  }

  function options(t) {
    const host = $("options");
    host.replaceChildren();
    for (const o of t.options) {
      const b = document.createElement("button");
      b.type = "button";
      b.className = `tile ${o.tile}`;
      b.textContent = t.held ? "" : o.text;
      b.disabled = o.tile !== "open";
      if (o.tile === "answer") b.append(" ✓");
      if (o.tile === "wrongpick") b.append(" ✗");
      b.addEventListener("click", () => dispatch(t.held ? round.showOptions(now()) : round.choose(o.text, now())));
      host.append(b);
    }
  }

  function button(label, onClick, primary = false) {
    const b = document.createElement("button");
    b.type = "button";
    b.className = primary ? "primary" : "quiet";
    b.textContent = label;
    b.addEventListener("click", onClick);
    return b;
  }

  function controls(t) {
    const host = $("controls");
    host.replaceChildren();
    if (t.primary === "submit") host.append(button("Check", submit, true));
    if (t.confirm === "always") host.append(button("Continue", () => dispatch(round.confirm(now())), true));
    if (t.giveUp === "dontknow") host.append(button("Don't know", () => dispatch(round.dontKnow(now()))));
    if (t.giveUp === "next") host.append(button("Next", () => dispatch(round.giveUp(now())), true));
    if (t.giveUp === "skip") {
      host.append(button("Skip", () => dispatch(t.slot === "writeout" ? round.skipCopy(now()) : round.giveUp(now()))));
    }
    if (t.cantListen) host.append(button("Can't listen right now?", () => dispatch(round.showPromptText(now()))));
  }

  function submit() {
    const t = round.card();
    const text = $("field").value;
    dispatch(t.slot === "writeout" ? round.copySubmit(text, now()) : round.submit(text, now()));
  }

  /** Each side is said once per card, from the moment kern hands it over (`Reading`). */
  function read(t) {
    if (t.promptSaying && said.prompt !== t.key) { said.prompt = t.key; Sound.say(t.promptSaying); }
    if (t.answerSaying && said.answer !== t.key) { said.answer = t.key; setTimeout(() => Sound.say(t.answerSaying), 300); }
  }

  // ---------- a board of pairs ----------

  function board(b) {
    globalThis.__board = b;
    column($("pairs-words"), b.words, "word");
    column($("pairs-meanings"), b.meanings, "meaning");
  }

  function column(host, faces, sideName) {
    host.replaceChildren();
    faces.forEach((f, i) => {
      const el = document.createElement("button");
      el.type = "button";
      el.className = `tile face ${f.state}`;
      el.lang = f.lang;
      el.textContent = f.text;
      el.disabled = f.state === "matched";
      el.addEventListener("click", () => dispatch(round.tapBoard(sideName, i, now())));
      host.append(el);
    });
  }

  // ---------- wiring ----------

  $("field-form").addEventListener("submit", (e) => { e.preventDefault(); submit(); });
  $("field").addEventListener("input", (e) => {
    const t = round?.card();
    if (t && (t.slot === "typed" || t.slot === "writeout")) dispatch(round.input(e.target.value, now()));
  });
  $("replay").addEventListener("click", () => Sound.say(round?.card()?.promptSaying));

  return { start };
})();
