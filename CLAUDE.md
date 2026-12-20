# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Conway's Game of Life as a Kotlin Multiplatform / Compose Multiplatform app (Android, Desktop JVM, iOS). Published on Google Play as `kmp.project.gameoflife`. Existing code comments are largely in French; user-facing strings live in resources (`values` in English, `values-fr` in French).

## Commands

```
./gradlew :desktopApp:run                 # run the desktop app
./gradlew :androidApp:assembleRelease     # release build (version code/name in androidApp/build.gradle.kts)
./gradlew :shared:jvmTest                 # JVM tests of the shared module
./gradlew :shared:testAndroidHostTest     # Android host tests of the shared module
ktlint '**/src/**/*.kt' '*.gradle.kts' '*/*.gradle.kts'      # lint (add -F to fix)
```

Run a single test: `./gradlew :shared:jvmTest --tests "kmp.project.gameoflife.SomeTest"` (or `--tests "*SomeTest.method"`). Long builds can be run in the background.

Tests: pure logic in `shared/src/commonTest` (e.g. `BoardCameraTest`), Compose UI tests with simulated mouse input in `shared/src/jvmTest` (`runComposeUiTest`).

Formatting: ktlint 2.0.0 CLI (Homebrew), `ktlint_official` style, configured in `.editorconfig` (`@Composable` functions are exempt from `function-naming`). Run it with the patterns above: without them it also formats the generated code in `build/` folders, and the quotes stop the shell from expanding `**`. Keep formatting-only changes in their own commit. ktlint is not wired into Gradle or CI yet.

## Gotchas

- `spacing/CellularSpace` is a `MutableMap<Pair<Int,Int>, Cell>` (cells are objects, not array slots) on a **toroidal** grid. `evolve()` computes each cell's neighbours with hand-written wrap-around branches for corners/edges/interior. Change neighbour logic carefully; it is easy to break wrapping.
- Onboarding is a flag inside the Game route, not a navigation destination.
- New ViewModels, use cases or repositories must be registered in the Koin `appModule` (`di/Module.kt`).
- The DB is seeded on creation by `DatabaseCallback` using `InitialData.kt`.

## Contributing

`CONTRIBUTING.md`: work on a feature branch (never directly on `main`), descriptive commit messages, PRs target `main`.

Language: write all new code, identifiers, code comments, commit messages and PR descriptions in English, even next to existing French comments. Do not translate existing French comments unless asked. User-facing text goes in string resources, in both `values` and `values-fr`.

## Room schema

Schemas are exported to `shared/schemas/` (Room 3). When changing the `Pattern` entity or DB version, add a migration and commit the regenerated schema JSON (currently version 1, `schemas/.../1.json`).

## Kotlin Multiplatform library selection

When adding or recommending Kotlin Multiplatform dependencies,
query the klibs.io MCP (https://api.klibs.io/mcp) before choosing a library.

Use it to verify dependency metadata:

- supported targets,
- maven coordinate,
- latest versions or latest stable versions,
- license,
- maintenance/activity signals,
- comparable alternatives
- etc.