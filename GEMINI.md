# GEMINI.md - Mlog Dev Tools

## Project Overview

**Mlog Dev Tools** (formerly *Mlog Assertions*, internal mod ID: `mlog-assertions-8`) is a Java mod for [Mindustry](https://github.com/Anuken/Mindustry) focused on easing logic debugging and development in Mindustry Logic (`mlog`). It integrates with both the desktop (JVM) and mobile (Android) versions of the game.

### Core Capabilities
- **Enhanced Inspect Screens**: Full-precision variable formatting, hexadecimal/decimal toggle, variable sorting/filtering, and clipboard export/import for processors (**Vars** screen), memory cells/banks (**Memory** screen), and world blocks (**Properties** screen via triple-tap).
- **Instruction Overrides**: Allows increasing the per-processor instruction limit (up to +1000) to inject debugging logic.
- **State Snapshots**: Captures block and processor states (`isolated`, `connected`, `recording`, and `global`), with UI inspection and restore support.
- **Execution Profiler**: Real-time opcode execution counters, syntax-highlighted instruction displays, and clipboard export.
- **In-Game Logging**: Dedicated `log` instruction and UI viewer with log levels, categories, live/paused/suspended modes, and export options.
- **Map Overlays & Indicators**: Visual indicators on the map for stopped processors, wait states, and failed assertions.
- **Subframe Update Order**: Displays processor execution ordering on the map and optionally enforces nominal position-based update order.
- **Silent Parse Error Protection**: Captures unhandled mlog parse errors during schematic placement or map loading, alerting the player and preventing code loss.
- **Custom Logic Instructions**: Adds debugging opcodes (`assert`, `assertbounds`, `assertequals`, `asserttype`, `assertflush`, `assertprints`, `breakpoint`, `error`, `log`, `profile`, `restart`, `snapshot`, `systemlog`).

### Architecture & Source Layout
The repository is structured as a single Gradle module. Sources live directly under `src/` (not `src/main/java`) under package `cardillan.mlogassertions`:
- **`src/cardillan/mlogassertions/MlogDevTools.java`**: Main mod entry point extending `mindustry.mod.Mod`. Registers listeners on `EventType.ClientLoadEvent`.
- **`src/cardillan/mlogassertions/logic/`**: Logic instruction statements, mlog parser/compiler hooking, execution instrumentation (`InstrumentationEngine`), and silent error handling (`ParseErrorHandler`).
- **`src/cardillan/mlogassertions/ui/`**: Mindustry Arc-based UI dialogs (`VarsDialog`, `SnapshotsDialog`, `ProfileDialog`, `LogDialog`), map overlays (`MapIndicators`), and configuration fragment replacements (`BuildConfiguration`, `LogicDialogAddon`).
- **`src/cardillan/mlogassertions/data/`**: Runtime models for snapshots, variables, custom game rules, indexes, and log messages.
- **`src/cardillan/mlogassertions/auxiliary/`**: Ephemeral runtime data store (`AuxiliaryStore`) keyed by `Senseable` blocks. Holds transient state (profiling, logs, snapshots) that must not be persisted into map save files.
- **`assets/`**: Sprite assets (`assets/sprites/`) and localization bundles (`assets/bundles/`). Bundles are packaged directly to the root of the output JAR (`bundles/bundle.properties`).
- **`mod.hjson`**: Mod metadata file packaged at the JAR root.

---

## Technology Stack & Requirements

- **Language / Runtime**: Java 17 (source and target compatibility).
- **Build Tool**: Gradle 9.8 (Kotlin DSL: `build.gradle.kts`).
- **Target Game Version**: Mindustry `v160.5` (defined in `build.gradle.kts` and `mod.hjson`).
- **Android Tooling**: Android SDK (`ANDROID_HOME` or `ANDROID_SDK_ROOT`) with build-tools (specifically `d8` / `d8.bat`) configured to desugar bytecode down to `--min-api 21`.

---

## Building and Verification

Always prefer using the project Gradle wrapper (`./gradlew` on Linux/macOS, `.\gradlew.bat` on Windows).

### Primary Build Commands

```bash
# Compile and build desktop JAR (fast validation)
./gradlew jar

# Build full release JAR (Desktop bytecode + Android classes.dex)
./gradlew deploy

# Clean build artifacts
./gradlew clean
```

### Build Artifacts
- `./gradlew jar`: Produces `build/libs/MlogDevTools-v160.5.jar` containing compiled `.class` files, `mod.hjson`, `icon.png`, and assets.
- `./gradlew deploy`: Runs `jar`, executes `jarAndroid` (desugaring via `d8`), and merges both into `build/libs/MlogDevTools.jar`. This is the distribution artifact required for desktop and Android compatibility.

### Verification Notes
- There are no automated unit tests or linting tasks configured in the build (`test` and `check` tasks have no test targets).
- Primary verification is done by checking compilation via `./gradlew jar` and building release bundles with `./gradlew deploy`.

---

## Development Conventions & Guidelines

### Android & Java API Compatibility
- **API Desugaring Limits**: The Android build targets `--min-api 21` without core-library desugaring. Standard Java 11+ methods added to Android only in API 33 (such as `String.repeat` or `String.isBlank`) **MUST NOT** be used; they will throw runtime `NoSuchMethodError` on Android < 13. Use Arc/Mindustry utilities (such as `arc.util.Strings`) or manual loops instead.
- **Language Features**: Pattern-matching `instanceof`, `switch` expressions/arrow syntax, and `var` are supported through `d8`. Avoid records, sealed classes, text blocks, or Java Stream APIs.
- **Reflection on Android**: While game and mod classes are accessible without JPMS module boundaries, `Class.getDeclaredFields()` order is non-deterministic on Android ART. Code mapping `LVar` fields or parameters must never rely on declaration order.

### Reflection & Mindustry Internals
- The mod heavily hooks into private Mindustry and Arc APIs:
  - `LParser` constructor, `parse`, `tokens`, and statements.
  - `LogicDialog.executor`, `BaseDialog.wasPaused`, and `LogicDialog.globalsDialog`.
  - `BlockConfigFragment.table` and `InputHandler.config`.
  - `MemoryBuild` internal arrays (`sentinel`, `objectMemory`, `numberMemory`).
  - `LExecutor.maxInstructions` and `CustomRulesDialog.rules`.
- `Accessor`: A mutable singleton helper for navigating dialog hierarchies. **Only use on the main game thread.**
- `InstrumentationEngine`: Explicitly maps vanilla `LInstruction` classes to statement metadata for syntax highlighting and profiling. When upgrading Mindustry versions, ensure newly introduced instructions are registered.

### Mod Metadata & Identifiers
- **Mod ID Stability**: The mod ID is `mlog-assertions-8` (in `mod.hjson` and `Constants.modName`). Do not change this ID; doing so breaks compatibility with saved configurations and existing installations.
- **Version Alignment**:
  - `minGameVersion` in `mod.hjson` must match `mindustryVersion` in `build.gradle.kts`.
  - Mod version is maintained in `mod.hjson`.
- **Persistent Identifiers**: Setting keys (`Constants.*`), custom rule keys, and custom instruction opcodes (`assert`, `breakpoint`, `log`, etc.) are persistent identifiers. Do not rename existing ones.

### State & Lifecycle Conventions
- **Non-Persistent Data**: Do not attach custom persistent fields directly to Mindustry block instances. All mod-specific runtime data (snapshots, profiling counters, in-game logs, indicators) must reside in `AuxiliaryStore`, which properly handles map lifecycle and reset events.
- **Subframe Update Ordering**: Enforcing nominal update order replaces `Groups.build` with `OrderedBuildingGroup`. This alters core game engine behavior and is a known multiplayer risk. Ensure it resets properly on map unload.

### UI & Localization
- All user-facing strings must be localized using Arc bundle keys.
- Update both `assets/bundles/bundle.properties` and `assets/bundles/bundle_zh_CN.properties` when introducing or modifying user-facing text.
