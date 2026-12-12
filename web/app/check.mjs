// Headless walk of a newcomer through the web app (see --help).
import { createRequire } from "node:module";
import { mkdirSync, writeFileSync } from "node:fs";

const HELP = `Walks a first visit in headless Chromium: the onboarding (English → French), the tour,
the first round answered whole, the Orchard with an area sown, a reload that must keep the
progress, the second round, and the credits. Screenshots and a log go to SHOTS_DIR.

usage: node web/app/check.mjs SITE_URL SHOTS_DIR HEADLESS_CHROME
  SITE_URL serves web/app/build/site (scripts/web-app.sh);
  playwright-core is read from web/app/build/check/ (npm i playwright-core there).`;

const [, , url, shots, chrome] = process.argv;
if (url === "-h" || url === "--help") {
  console.log(HELP);
  process.exit(0);
}
if (!url || !shots || !chrome) {
  console.error("bad arguments; see --help");
  process.exit(2);
}
const require = createRequire(new URL("./build/check/", import.meta.url));
const { chromium } = require("playwright-core");

mkdirSync(shots, { recursive: true });
const browser = await chromium.launch({ executablePath: chrome });
const page = await browser.newPage({ viewport: { width: 420, height: 860 } });
const errors = [];
const log = [];
page.on("pageerror", (e) => errors.push(String(e)));
page.on("console", (m) => m.type() === "error" && errors.push(m.text()));
const shot = (name) => page.screenshot({ path: `${shots}/${name}.png`, fullPage: true });
const wait = (ms) => page.waitForTimeout(ms);
const answers = () => page.evaluate(() => {
  const doc = JSON.parse(localStorage.getItem("spross.document") ?? "{}");
  return Object.values(doc.boxes ?? {}).reduce((n, b) => n + Object.values(b.cards ?? {}).reduce((m, c) => m + c[1].length, 0), 0);
});

// ---------- the first visit ----------
await page.goto(url);
await page.evaluate(() => localStorage.clear());
await page.reload();
await page.waitForSelector("#onboarding:not([hidden])");
await page.click("#sources >> text=English");
await page.click("#targets >> text=Français");
await shot("01-onboarding-languages");
await page.click("#to-tour");
await shot("02-onboarding-tour");
await page.click("#start");
await page.waitForSelector("#round:not([hidden])");

// ---------- a round, answered the way a learner might ----------
async function playRound(tag) {
  let typo = false;
  let wrongPick = false;
  const seen = new Set();
  for (let step = 0; step < 120; step++) {
    if (await page.isVisible("#done")) break;
    if (await page.isVisible("#pairs")) {
      const b = await page.evaluate(() => globalThis.__board);
      if (!seen.has("board")) { seen.add("board"); await shot(`${tag}-board`); log.push(`${tag} board of ${b.words.length}`); }
      // Pair each word with its meaning: the order of cardIds is not exposed, so try faces until a match lands.
      const open = (list) => list.map((f, i) => [f, i]).filter(([f]) => f.state !== "matched");
      const [w] = open(b.words);
      if (!w) { await wait(1500); continue; }
      for (const [, mi] of open(b.meanings)) {
        await page.click(`#pairs-words > :nth-child(${w[1] + 1})`);
        await page.click(`#pairs-meanings > :nth-child(${mi + 1})`);
        const after = await page.evaluate(() => globalThis.__board);
        if (after.words[w[1]].state === "matched") break;
      }
      await wait(200);
      continue;
    }
    const t = await page.evaluate(() => {
      const t = globalThis.__turn;
      return t && {
        key: t.key, slot: t.slot, held: t.held, giveUp: t.giveUp, confirm: t.confirm, feedback: t.fieldFeedback,
        prompt: t.prompt.text, form: t.prompt.form, answer: t.answer.text, slotLang: t.slotLang,
        target: [t.prompt, t.answer].find((s) => s.lang === "fr")?.text,
        options: t.options.map((o) => [o.text, o.tile]),
      };
    });
    if (!t) { await wait(300); continue; }
    const first = !seen.has(t.key);
    seen.add(t.key);
    if (first) log.push(`${tag} ${t.key}: ${t.slot} prompt=${t.prompt ?? "(" + t.form + ")"}`);
    if (first && seen.size <= 3) await shot(`${tag}-card-${seen.size}-${t.key}`);
    if (t.slot === "choices") {
      if (t.held) { await wait(400); continue; }
      const open = t.options.filter(([, tile]) => tile === "open");
      if (!open.length) {
        if (t.giveUp === "next") { await shot(`${tag}-choice-missed-${t.key}`); await page.click("#controls >> text=Next"); }
        else await wait(400);
        continue;
      }
      // One wrong pick on the first choice card, to see the miss and its write-out; the right one elsewhere.
      const answer = t.answer.split(" / ")[0];
      const right = open.find(([text]) => text === answer || answer.includes(text) || text.includes(answer));
      const pickText = !wrongPick ? (open.find(([text]) => text !== right?.[0]) ?? right)[0] : (right ?? open[0])[0];
      wrongPick = true;
      await page.click(`#options >> text="${pickText}"`);
    } else if (t.slot === "writeout") {
      await shot(`${tag}-writeout-${t.key}`);
      await page.fill("#field", "");
      await page.type("#field", t.target);
    } else if (t.confirm === "always") {
      await shot(`${tag}-almost-${t.key}`);
      await page.click("#controls >> text=Continue");
    } else if (t.giveUp === "next") {
      await page.click("#controls >> text=Next");
    } else if (t.slot === "typed" && t.feedback === "neutral") {
      const answer = (t.slotLang === "fr" ? t.target : t.answer).split(" / ")[0];
      const slip = !typo && answer.length > 5;
      typo ||= slip;
      await page.fill("#field", "");
      await page.type("#field", slip ? answer.slice(0, -2) + answer.at(-1) : answer, { delay: 15 });
      if (slip) await page.keyboard.press("Enter");
    } else if (t.feedback === "revealed") {
      await page.click("#controls >> text=Skip");
    }
    await wait(1500);
  }
  await page.waitForSelector("#done:not([hidden])", { timeout: 5000 });
  await shot(`${tag}-done`);
  log.push(`${tag} done: ${await page.textContent("#done-parts")}`);
}

await playRound("03-round1");
const afterFirst = await answers();
await page.click("#done-home");
await shot("04-today");

// ---------- the Orchard ----------
await page.click("nav >> text=Orchard");
await page.waitForSelector("#box:not([hidden])");
await shot("05-orchard");
const sow = page.locator(".shelf .round-button").first();
const sowLabel = await sow.getAttribute("aria-label");
await sow.click();
await page.click(".shelf .shelf-name >> nth=0");
await shot("06-orchard-sown");
log.push(`orchard: ${sowLabel}`);

// ---------- a reload keeps everything ----------
await page.reload();
await page.waitForSelector("#home:not([hidden])");
const afterReload = await answers();
log.push(`answers in the stored box: after round 1 ${afterFirst}, after reload ${afterReload}`);
await shot("07-today-after-reload");
if (await page.isVisible("#home-round")) {
  await page.click("#home-round");
  await page.waitForSelector("#round:not([hidden])");
  await playRound("08-round2");
  await page.click("#done-home");
}
log.push(`answers in the stored box at the end: ${await answers()}`);

// ---------- You ----------
await page.click("nav >> text=You");
await page.click("#show-credits");
await shot("09-you-credits");
log.push(`last sound: ${await page.evaluate(() => globalThis.__lastPlayed ?? null)}`);

writeFileSync(`${shots}/walk.txt`, [...log, "", ...errors.map((e) => `error: ${e}`)].join("\n") + "\n");
console.log(log.join("\n"));
if (errors.length) console.log("errors:\n" + errors.join("\n"));
await browser.close();
