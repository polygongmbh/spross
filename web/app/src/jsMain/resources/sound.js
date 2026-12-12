"use strict";

// Sound: the app's chimes, and a word said — its recording where the catalog holds one,
// played unmodified with kern's gain, lead and end applied here, else the browser's voice.

const Sound = (() => {
  let ctx = null;
  const buffers = new Map();

  function context() {
    ctx ??= new (globalThis.AudioContext ?? globalThis.webkitAudioContext)();
    if (ctx.state === "suspended") ctx.resume();
    return ctx;
  }

  async function buffer(url) {
    if (!buffers.has(url)) {
      buffers.set(url, fetch(url).then((r) => r.arrayBuffer()).then((b) => context().decodeAudioData(b)));
    }
    return buffers.get(url);
  }

  async function play(url, { gainDb = 0, leadMs = 0, endMs = 0 } = {}) {
    try {
      const c = context();
      const src = c.createBufferSource();
      src.buffer = await buffer(url);
      const gain = c.createGain();
      gain.gain.value = Math.pow(10, gainDb / 20);
      src.connect(gain).connect(c.destination);
      const start = leadMs / 1000;
      const length = endMs > leadMs ? (endMs - leadMs) / 1000 : undefined;
      src.start(0, start, length);
      globalThis.__lastPlayed = url;
    } catch {
      // A file that will not load or decode stays silent; the card goes on.
    }
  }

  function chime(name) {
    play(`sounds/${name}.wav`);
  }

  function say(s) {
    if (!s) return;
    if (s.recordingPath) {
      play(`catalog/${s.recordingPath}`, { gainDb: s.gainDb, leadMs: s.leadMs, endMs: s.endMs });
      return;
    }
    // why: live synthesis only, never recorded or kept (docs/audio-licensing.md § 4).
    if (!globalThis.speechSynthesis) return;
    const u = new SpeechSynthesisUtterance(s.utterance);
    u.lang = s.lang;
    speechSynthesis.speak(u);
    globalThis.__lastPlayed = `voice:${s.utterance}`;
  }

  function voiceLangs() {
    const voices = globalThis.speechSynthesis?.getVoices() ?? [];
    return [...new Set(voices.map((v) => v.lang.slice(0, 2)))];
  }

  return { chime, say, voiceLangs };
})();
