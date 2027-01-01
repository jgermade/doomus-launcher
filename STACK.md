# STACK.md

Project-specific stack, architecture boundaries, verification commands, and conventions for **doomus-launcher**.
Read alongside [`AGENTS.md`](./AGENTS.md). Where they conflict, this file wins for project-specific rules.

## Tech stack

- **Language:** Kotlin (2.1.x)
- **UI:** Jetpack Compose + Material 3 (Edge-to-edge)
- **Android SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 29` (Android 10)
- **Application ID / root package:** `com.doomus.launcher`
- **Build system:** Gradle Wrapper (Kotlin DSL + Version Catalog in `gradle/libs.versions.toml`), JDK 17
- **App discovery & launch:** `android.content.pm.LauncherApps` + `LauncherApps.Callback`
- **Widgets (Phase 3):** `android.appwidget.AppWidgetHost` + `AppWidgetManager`
- **Persistence:** Jetpack DataStore + `kotlinx.serialization` (JSON)
- **Concurrency:** Kotlin Coroutines & `StateFlow`
- **Testing:** JUnit 4 + Kotlin Coroutines Test (JVM unit tests)

## Architecture boundaries

```text
app/src/main/java/com/doomus/launcher/
├── model/          # Pure Kotlin domain models (@Serializable); no Compose or View dependencies
├── data/           # Platform adapters & repositories (LauncherApps, IconCache, DataStore)
├── ui/             # Jetpack Compose UI, theme, ViewModels / state holders, root drag overlay
└── MainActivity.kt # HOME launcher entry point
```

Key boundaries and invariants:

1. **Domain models (`model/`) stay pure Kotlin:** Keep `ComponentKey`, `Item`, `Placement`, `DesktopItem`, and `AppInfo` free of Android `View`/`Compose` dependencies so they serialize cleanly and run in fast JVM unit tests.
2. **Single source of truth for installed apps:** All app listing, launching, and package change observation goes through `AppRepository` (backed by `LauncherApps`). Never query `PackageManager.queryIntentActivities` directly from UI code.
3. **Icon loading is off the main thread:** Icons are loaded on a background dispatcher and stored in `IconCache` (bounded memory cache), invalidated when packages change, uninstall, or display density changes.
4. **Root-level drag state (Phase 1+):** Drag-and-drop gestures that cross between the panel and desktop must be coordinated at the root overlay layer so collapsing or recomposing the panel does not cancel pointer input.
5. **Widget lifecycle hygiene (Phase 3+):** Every allocated `appWidgetId` that is cancelled or removed from the desktop must be freed with `AppWidgetHost.deleteAppWidgetId`.

## Verification commands

Run from the repository root before considering any task done:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Environment requirements for local builds:

- `JAVA_HOME` pointing to JDK 17 (e.g. `/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home`)
- `ANDROID_HOME` (or `sdk.dir` in git-ignored `local.properties`) pointing to an Android SDK with `platforms;android-36` and `build-tools;36.0.0`

## Permissions & security invariants

- Only declare permissions strictly needed by the current phase.
- `QUERY_ALL_PACKAGES` (or `<queries>` for `ACTION_MAIN` / `CATEGORY_LAUNCHER`) is allowed so app discovery works both as the default home app and during development before setting default home.
- Never commit `local.properties`, keystores (`*.jks`, `*.keystore`), or secrets.

## Git workflow

- Small, focused commits with clear English messages.
- Keep `.tmp/` git-ignored for scratch output.
- Update `RECORD/` and `ROADMAP/` per [`AGENTS.md`](./AGENTS.md).
