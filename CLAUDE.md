# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Conway's Game of Life as a Kotlin Multiplatform / Compose Multiplatform app (Android + Desktop JVM). Published on Google Play as `kmp.project.gameoflife`. Existing code comments are largely in French; user-facing strings live in resources (`values` in English, `values-fr` in French).

## Commands

```
./gradlew :composeApp:run                 # run the desktop app
./gradlew :androidApp:assembleDebug       # build Android debug APK
./gradlew :androidApp:assembleRelease     # release build (version code/name in androidApp/build.gradle.kts)
./gradlew :composeApp:desktopTest         # desktop/JVM tests of the shared module
./gradlew :androidApp:testDebugUnitTest   # Android unit tests
ktlint '**/src/**/*.kt' '*.gradle.kts' '*/*.gradle.kts'      # lint (add -F to fix)
```

Run a single test: `./gradlew :composeApp:desktopTest --tests "kmp.project.gameoflife.SomeTest"` (or `--tests "*SomeTest.method"`). Long builds can be run in the background.

Tests: pure logic in `composeApp/src/commonTest` (e.g. `BoardCameraTest`), Compose UI tests with simulated mouse input in `composeApp/src/desktopTest` (`runComposeUiTest`). `androidApp` only has the template tests.

Formatting: ktlint 2.0.0 CLI (Homebrew), `ktlint_official` style, configured in `.editorconfig` (`@Composable` functions are exempt from `function-naming`). Run it with the patterns above: without them it also formats the generated code in `build/` folders, and the quotes stop the shell from expanding `**`. Keep formatting-only changes in their own commit. ktlint is not wired into Gradle or CI yet.

## Architecture

Two Gradle modules (`settings.gradle.kts`):
- `composeApp`: KMP library holding all shared code (`commonMain`) plus `androidMain` and `desktopMain` (`jvm("desktop")` target). The desktop entry point is `desktopMain/.../Main.kt` (class `MainKt`).
- `androidApp`: thin Android application shell (`MainActivity`, `AndroidApp`) that depends on `composeApp`.

Dependencies are in `gradle/libs.versions.toml`. Stack: Compose Multiplatform + Material3, Koin (with the Koin compiler plugin), Room (KSP, bundled SQLite), DataStore preferences, Navigation Compose, Coil (Android).

### Layers (all under `composeApp/src/commonMain/kotlin/kmp/project/gameoflife`)

- `spacing/`: the simulation core. `CellularSpace` is a `MutableMap<Pair<Int,Int>, Cell>` (cells are objects, not array slots) on a **toroidal** grid. `evolve()` clones the grid and computes each cell's neighbours with hand-written wrap-around branches for corners/edges/interior, then calls `Cell.changeState`. Change neighbour logic carefully; it is easy to break wrapping.
- `ui/game/GameLoop.kt`: `runGameLoop` evolves the space in a coroutine, delay derived from a speed `StateFlow` (`150 / speed` ms).
- `ui/`: `GameOfLifeViewModel`, `ButtonsViewModel`, `MovablePatternViewModel`, `ThemeViewModel`, with `GameUiState`; composables in `board/`, `settings/`, `onboard/`, `theme/`, `pattern/`. Drag & drop of patterns onto the board is in `ui/draganddrop/` and `ui/pattern/`.
- `domain/` (use cases `AddAPattern`, `DeletePattern`, `GetAllPatterns`) → `data/` (`PatternRepository`, `ThemeRepository`, Room `GameOfLifeDatabase`/`PatternDao`/`Pattern` entity). Patterns are parsed from RLE (`data/utils/RleParser.kt`); the DB is seeded on creation by `DatabaseCallback` using `InitialData.kt`.
- `App.kt` / `Screens.kt`: Navigation Compose host with two routes (Game, Settings); onboarding is a flag inside the Game route (not a nav destination), backed by the `OnboardingUtils` interface (platform implementations in `androidMain`/`desktopMain`).
- `di/Module.kt`: Koin `appModule` (`singleOf`/`factoryOf`/`viewModelOf`). New ViewModels, use cases or repositories must be registered here. `initKoin` combines it with `platformModule()`.

### Platform split

`expect`/`actual` declarations (`Platform.kt`, `platformModule()`, onboarding utils) have implementations in `androidMain` and `desktopMain`. The platform module supplies the `RoomDatabase.Builder` for each target.

## Contributing

`CONTRIBUTING.md`: work on a feature branch (never directly on `main`), descriptive commit messages, PRs target `main`.

Language: write all new code, identifiers, code comments, commit messages and PR descriptions in English, even next to existing French comments. Do not translate existing French comments unless asked. User-facing text goes in string resources, in both `values` and `values-fr`.

## Room schema

Schemas are exported to `composeApp/schemas/`. When changing the `Pattern` entity or DB version, add a migration and commit the regenerated schema JSON (currently version 1, `schemas/.../1.json`).
