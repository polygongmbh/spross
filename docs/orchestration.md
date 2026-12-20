# Multi-agent orchestration
How a multi-agent wave is launched and conducted; single-agent sessions do not need it.

## Agent sizing

- Offload open-ended research and large implementations to subagents;
  hand each the relevant spec + the relevant `docs/` pointer.
- A new device or form factor hands the assessment and the builders the platform's guidance (`CLAUDE.md`; also WWDC and SDK doc comments)
  before any layout is designed.
- Fewer, larger agents: batch 2–3 work packages per agent, share context via a short digest.
- A wave of small corrections runs 2–3 builders at most;
  the conductor cherry-picks them onto main, reviews and fixes there,
  and recordings wait for the minor release's sweep (`docs/release.md`).
- The conductor merges, gates and commits; 
  code, catalog and research work goes through builders,
  only small corrections and quick lookups stay in session
- Once a builder's branch is on main, the conductor removes its worktree and branch (`git worktree remove -f -f`, `git branch -D`):
  the harness keeps a worktree that holds commits, each with its own build folders, which fill the disk.
- A running builder gets no mid-flight amendments except a cut that saves wasted work;
  rulings are settled with the user first and land after the merge.

## Verification agents

- A content gap pass ships every gap it found rather than parking some as a later tier; 
  a Sonnet agent with web access (if the dictionaries are inconclusive) fact-checks the unclear words, and cuts still go to the user.
- Generated visuals (icons, the procedural trees) get an independent review agent before they count as fixed:
  several renders across seeds and maturities, the user's complaints as its criteria, measured numbers and the smallest fix back,
  kept warm through SendMessage between rounds.

## Concurrency

- One writer per source tree per wave. `kern/build/kotlin` is shared mutable state;
  overlapping Gradle runs corrupt it (`Unresolved reference` in files nobody touched).
  Fix: `rm -rf kern/build/kotlin`, rebuild — never a source edit.
  `xcodebuild`'s pre-build phase also reads/writes the kern framework, so it is a cache writer too.
- iOS runs on `xsim 'iPhone 17'`; `iPhone 18 Pro Max` only when a change is about screen size,
  and an agent never creates a simulator.
  An assessment launches the app once and walks it with `idb ui` (`describe-all`, `tap`, `swipe`, `text`);
  a relaunch is only for a clean state, never to reach the next screen.
  A builder that needs an on-screen check takes it once, after its last step, on one booted simulator;
  that pass saves its captures for the store when a release is near.
- `dup-scan` (dotfiles) ranks duplicated Swift/Kotlin code (never a gate; `--why` lists repeated `// why:` comments) — the report to hand a cleanup wave.
- `scripts/catalog-format.py --fix` rewrites the WHOLE repo — only the conductor runs it,
  after all agents are done. Agents that need valid JSON write through the formatter's own
  `formatted()` function on their files only.

## Gates

- Quiet output: `gradle --console=plain -q`, `xcodebuild -quiet`, pipe long logs to a file.
- Full gates run once in the conductor, not per builder.
  In-flight checks target only the tests covering the change (`--tests 'Pattern'`).
- An on-screen check is proportionate (`CLAUDE.md` § Commit & release rules): one screenshot of a new screen or a doubtful fit,
  never a walk through every entry point; the owner's own device look catches the rest.
- `catalog/audio/**` is excluded from `:kern:jvmTest`'s input set (`kern/build.gradle.kts`):
  an audio edit reports UP-TO-DATE and needs `--rerun-tasks`.
