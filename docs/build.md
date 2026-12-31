# The kern boundary — what crosses to Swift, Android and the web
What changes when a kern type or function crosses to Swift, Android or the browser; pins, targets and the build wiring are the version catalog's, `kern/build.gradle.kts`'s and `project.yml`'s.
Neighbors: the engine contract `../kern/README.md`, what may run when `performance.md`.

- Only the app target links Kotlin; the widgets, the watch and its complications decode snapshots in plain Swift (`snapshots.md`).
- UI-crossing Kotlin types are data classes, so Swift sees value equality.
- Kotlin `Int` surfaces as `Int32`, and `Date` crosses as epoch milliseconds:
  `apple/App/Sources/KernBridge.swift` bridges both, never a call site.
- Engine boundary time is `nowEpochMillis: Long` + `tzId: String`,
  since kotlinx-datetime has no Swift `Date` bridging; `Instant` and `TimeZone` are constructed inside.
  The time zone is the device's current one, per call,
  and day keys are ISO whatever the device calendar.
- A Kotlin default value does NOT cross:
  adding a parameter to a UI-crossing type keeps every Kotlin caller compiling and breaks every Swift construction site,
  so the jvm and Android gates stay green and only an app build reports it.
- SKIE hands Swift every top-level function as a global, yet its `<File>Kt` facade stays callable,
  so a Swift call spelled through the facade (`CardKt.kindEmoji`) pins that function to its file.
- A generic CLASS crosses to Swift typed, a generic FUNCTION arrives opaque,
  so a reducer shared over a type parameter is a class with an object per use (`PairDrillRun`).
- androidMain's NFC actual mirrors jvmMain, and `:android` consumes the same facades as Swift.
- The browser sees only `@JsExport` facades, each its own bundle:
  the marketing page's `net.spross.kern.web`, kept small, and the web app's `net.spross.web` (`web/app/`, module `:webapp`).
  JS-clean types only, `Long` never crosses,
  and the page grades through the same `AnswerNormalizer` the apps build.
- The web app's time zone is `"SYSTEM"`, the browser's own:
  kotlinx-datetime knows no zone by name there without its tz database (~200 KiB).
- The browser target is Kotlin/JS IR, not Wasm: a Wasm probe reaching less than the facade came out larger (257 KiB gzip against the whole app's 245) and needs WasmGC.
