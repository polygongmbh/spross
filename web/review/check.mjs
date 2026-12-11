// Headless walk through one review round of the prototype (see --help).
import { createRequire } from "node:module";
import { mkdirSync, writeFileSync } from "node:fs";

const HELP = `Answers one whole round of the served page in headless Chromium,
screenshots the first cards, a near miss and the end, and reports the answers written back.

usage: node web/review/check.mjs PAGE_URL SHOTS_DIR HEADLESS_CHROME
  playwright-core is read from web/review/build/check/ (npm i playwright-core there).`;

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
const page = await browser.newPage({ viewport: { width: 520, height: 760 } });
const errors = [];
page.on("pageerror", (e) => errors.push(String(e)));
page.on("console", (m) => m.type() === "error" && errors.push(m.text()));

await page.goto(url);
await page.evaluate(() => localStorage.clear());
await page.reload();
await page.waitForSelector("#home:not([hidden])");
const logCount = () => page.evaluate(() => {
  const doc = JSON.parse(localStorage.getItem("spross-review-box"));
  return Object.values(doc.boxes.fr.cards).reduce((n, c) => n + c[1].length, 0);
});
const before = await logCount();
const openMs = await page.evaluate(() => globalThis.__openMs);
const shot = (name) => page.screenshot({ path: `${shots}/${name}.png` });
await shot("01-home");

await page.click("#start");
const turn = () => page.evaluate(() => {
  const t = globalThis.__turn;
  if (!t || document.querySelector("#turn").hidden) return null;
  const target = [t.prompt, t.answer].find((s) => s.lang === "fr")?.text;
  const answer = t.slotLang === "fr" ? target : t.answer.text?.split(" / ")[0];
  return { key: t.key, slot: t.slot, primary: t.primary, confirm: t.confirm, giveUp: t.giveUp,
    feedback: t.fieldFeedback, prompt: t.prompt.text, form: t.prompt.form, answer, target };
});
const settle = () => page.waitForTimeout(1600);

const seen = new Set();
const log = [];
let typo = false;
for (let step = 0; step < 60; step++) {
  const t = await turn();
  if (!t) break;
  const first = !seen.has(t.key);
  seen.add(t.key);
  log.push(`${t.key}: ${t.slot}/${t.primary ?? "-"}/${t.feedback} prompt=${t.prompt ?? "(" + t.form + ")"}`);
  if (first && seen.size <= 3) await shot(`02-card-${seen.size}-${t.key}`);
  if (t.slot === "selfGrade") {
    if (seen.size <= 6) await shot(`03-selfgrade-${t.key}`);
    await page.click("text=Knew it");
  } else if (t.primary === "reveal") {
    await page.click("#controls >> text=Show");
  } else if (t.confirm === "always") {
    await shot(`04-almost-${t.key}`);
    await page.click("#controls >> text=Continue");
  } else if (t.giveUp === "next") {
    await page.click("#controls >> text=Next");
  } else if (t.slot === "writeOut") {
    await page.fill("#field", "");
    await page.type("#field", t.target);
  } else if (t.slot === "typed" && t.feedback === "neutral") {
    // why: one slip on the first word long enough to hold one, to see the near-miss hold.
    const slip = !typo && t.answer.length > 5;
    typo ||= slip;
    await page.fill("#field", "");
    await page.type("#field", slip ? t.answer.slice(0, -2) + t.answer.at(-1) : t.answer, { delay: 20 });
    if (slip) await page.keyboard.press("Enter");
  } else if (t.feedback === "revealed") {
    await page.click("#controls >> text=Skip");
  }
  await settle();
}
await page.waitForSelector("#done:not([hidden])", { timeout: 5000 }).catch(() => {});
await shot("05-done");
const after = await logCount();
const said = await page.evaluate(() => globalThis.__lastSaid ?? null);
const done = await page.textContent("#done-line");
writeFileSync(`${shots}/walk.txt`, [...log, "", `opened in ${openMs} ms`, `logs ${before} -> ${after}`, `last said: ${said}`, done, ...errors].join("\n") + "\n");
console.log(log.join("\n"));
console.log(`catalog + box opened in ${openMs} ms; answers in box: ${before} -> ${after}; ${done}; last said: ${said}`);
if (errors.length) console.log("errors:\n" + errors.join("\n"));
await browser.close();
