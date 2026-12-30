"use strict";

// The Orchard screen: kern's groups and areas (BoxBrowser), each area sown or unsown whole, its words paused and woken.
// Uses app.js's app, profile, save and show.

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
      s.control === "queue" ? app.queueArea(s.area, now()) : app.unqueueArea(s.area, now());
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
    if (c.state === "queued") act("Unsow", () => app.unqueueCard(c.id, now()));
    if (c.state === "suspended") act("Wake", () => app.setSuspended(c.id, false, now()));
    if (STATES[c.state] && !["queued", "suspended"].includes(c.state)) act("Stop asking", () => app.setSuspended(c.id, true, now()));
    list.append(li);
  }
  return list;
}
