# AGENTS.md

Mlog Dev Tools is a **Mindustry Java mod** (formerly Mlog Assertions). Single Gradle module; sources live in `src/` (not `src/main/java`, configured in `build.gradle.kts`) under `cardillan.mlogassertions`.

## Build / verification

- JDK 17. Use the wrapper: `./gradlew` on Linux/macOS, `.\gradlew.bat` on Windows. Commands below use the Unix form.
- `./gradlew jar` — compile check; produces `build/libs/MlogDevTools-<mindustryVersion>.jar` containing compiled classes, `mod.hjson`, `icon.png`, and `assets/**`.
- `./gradlew deploy` — the CI/release build: runs `jar` + `jarAndroid`, then merges both into `build/libs/MlogDevTools.jar`. The result contains desktop `.class` files and `classes.dex` for Android.
- `jarAndroid` requires `ANDROID_HOME` or `ANDROID_SDK_ROOT` with an installed platform and `d8` (`d8.bat` on Windows) on `PATH` (CI adds `$ANDROID_HOME/build-tools/34.0.0`). It runs `d8 --min-api 21`; the d8 version must support Java 17 class files (major version 61).
- `local.properties` is ignored by this build; the Android SDK path must come from the environment variables above.
- There are no test, lint, formatter, or typecheck tasks. Compiling and `deploy` are the available verification.
- Root `.bat` helpers hard-code the author's Java/Mindustry paths; prefer `gradlew` directly.

## Versioning and release

- `mod.hjson`, `icon.png`, and `assets/**` are packaged by `jar`; `src` contains no resources. Bundles live at the jar root (`bundles/...`), not under `assets/`.
- Keep the mod id `mlog-assertions-8` (`mod.hjson` `name` and `Constants.modName`) stable — the legacy id is intentional and changing it breaks mod identity.
- Keep `minGameVersion` in `mod.hjson` in sync with `mindustryVersion` in `build.gradle.kts` (currently `160.5`).
- `version` in `mod.hjson` is the only mod version number; release flow: bump it, commit as `Release X.Y.Z`, tag `vX.Y.Z`, publish a GitHub release. `release.yml` runs `./gradlew deploy` and uploads `build/libs/MlogDevTools.jar`; push/PR runs the same build via `commitTest.yml`.

## Architecture

- Entry point: `src/cardillan/mlogassertions/MlogDevTools.java`. Everything initializes on `ClientLoadEvent`: settings, data stores, parse handling, logic/instrumentation, game rules, then UI. There is no dedicated-server initialization.
- `logic/` = custom mlog statements + execution instrumentation; `ui/` = dialogs/overlays; `data/` = snapshot/variable/log models; `auxiliary/` = unsaved per-entity state.
- Data not saved with the map (logs, snapshots, profiling, map indicators) lives in `auxiliary/AuxiliaryStore`, keyed by `Senseable` and cleared on reset/build/config events. Do not attach it to block fields. Keys: `indicatorData`, `instrumentation`, `loggingData`, `snapshotRecord`.
- `data/MapIndex` keeps processor/memory indexes. When `forceNominalOrder` is enabled it replaces `Groups.build` with `OrderedBuildingGroup` and enforces position-based update order, changing core game behavior; it resets when returning to the menu. Treat as a compatibility/multiplayer risk.
- `ui/BuildConfiguration` replaces `InputHandler.config` with `DevToolsConfigFragment` and temporarily marks memory blocks configurable. `ui/LogicDialogAddon` watches `Vars.ui.logic` every frame so it still works when another mod (e.g. LogicSugar) replaces the dialog; `refreshEditorAddon()` is its reflective hook. Do not bind to a single editor instance.
- `Settings` registers persisted keys from `Constants`. Do not rename them. `snapshotLimit` really ends in `-0`; keep it that way.

## Mindustry integration and reflection

- The mod accesses internals by reflection: private `LParser` constructor/`parse`/`tokens`/`tok`/`statements`, `LogicDialog.executor`, `BaseDialog.wasPaused`, `LogicDialog.globalsDialog`, `BlockConfigFragment.table`/`selected`, `InputHandler.config`, `MemoryBuild.sentinel`/`objectMemory`/`numberMemory`, `CustomRulesDialog.rules`, and `LExecutor.maxInstructions`.
- `CustomGameRules` also reaches dialogs through `Accessor` chains (`Vars.ui.paused.rulesDialog`, `Vars.ui.custom.dialog.dialog`, `Vars.ui.editor.infoDialog.ruleInfo`, `Vars.ui.editor.playtestDialog.dialog`).
- `Accessor` is a mutable singleton; use it only on the game thread.
- `logic/InstrumentationEngine` explicitly registers every vanilla `LInstruction` class for profiling/snapshot support and syntax-highlight categories. New or changed Mindustry instructions need updating there; unregistered instructions fall back to reflected LVar fields and `LCategory.unknown`.
- `logic/ParseErrorHandler` installs byte[] config handlers and a `DevToolsLogicBuild` subclass to catch silent parse errors. It mutates global `LogicBlock.configurations`/`buildType`; scope is user-configurable.
- Custom opcodes are persistent identifiers: `assert`, `assertBounds`, `assertequals`, `assertflush`, `assertprints`, `asserttype`, `breakpoint`, `error`, `log`, `profile`, `restart`, `snapshot`, `systemlog`. `LogicStatements.register` ignores duplicate opcodes; pick unique ones.
- Mindustry is pinned to `v160.5`. Private members and instruction sets change between versions; compilation does not catch renamed fields, so check `InstrumentationEngine` and `ParseErrorHandler` on upgrades.

## Android compatibility

- A release artifact must contain `classes.dex`; `jar` alone is desktop-only. Always verify Android changes with `./gradlew deploy`, not just `jar`.
- d8 must desugar the Java 17 language features used here: pattern-matching `instanceof`, switch expressions/arrow labels, and `var`. There are currently no records, sealed classes, text blocks, or streams.
- Do not use `default` methods in interfaces; this build's Android/d8 setup has trouble compiling them. Put shared behavior in an abstract base class or the implementing classes instead.
- `String.repeat` and `String.isBlank` are Java 11 APIs added to Android in API 33. The build uses `--min-api 21` and does **not** enable core-library desugaring, so these can throw `NoSuchMethodError` on Android < 13. Prefer Arc/Strings helpers or manual loops on those paths and test on an older API level.
- Reflection works on Android because game/mod classes are not in named JDK modules, but `getDeclaredFields()` order is unspecified and can differ from desktop. Code that maps `LVar` fields by reflection order (instrumentation snapshots) must not assume desktop ordering.
- Do not assume that a successful desktop `jar` proves Android compatibility.

## Local references

- Mindustry source checkout: `C:\Home\Anuken\Mindustry`. This mod targets `v160.5` (see `build.gradle.kts`); use a matching Mindustry tag/commit when verifying version-specific APIs or reflection targets.

## Conventions / gotchas

- User-facing strings are in `assets/bundles/bundle.properties`; update `bundle_zh_CN.properties` when adding or changing them.
- Setting keys, game-rule keys, and custom instruction opcodes are persistent/user-visible identifiers. Do not rename existing ones.
- Keep changes consistent with the existing package split and Arc/Mindustry UI patterns.
