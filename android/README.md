# ThoughtLog - patient Android app

Skeleton for Task Set 1, milestone A: the project structure, one sample screen flow and
the quality checks. Everything here is synthetic; no real patient data, no secrets.

## What is in here

- Single-activity app, Jetpack Compose + Material 3, MVVM with `StateFlow`, Hilt for DI.
- Flow: Onboarding -> Lock -> Journal (Onboarding and Lock are placeholders until milestone C).
- Journal: type an entry (10,000 character cap), save, delete. Entries live in memory only.
- Security already on: `FLAG_SECURE` on the window, `allowBackup=false`, backup and
  data-extraction rules that exclude everything.
- Quality gates: `lint.xml` makes four accessibility checks and two hard-coded-text checks fail the
  build (they look at XML layouts and View code; Compose screens are checked by hand, see below),
  ktlint runs from Gradle, ViewModel unit tests run on the JVM, two instrumented tests run on the
  emulator (a smoke test and the journal flow).

## What you need

- Android Studio, current stable. It supplies the Android SDK, the emulators and the
  JDK (its bundled JBR). This project was built with Studio Rabbit 1 and JBR 25.
- In the SDK Manager: SDK Platform 37 (the compile SDK) and emulator images for API 26
  and API 36. Use a Google Play image for API 36, so TalkBack is available.
- In a terminal, `JAVA_HOME` points at Studio's `jbr` folder and `ANDROID_HOME` at the SDK.
- A build without Studio (command-line SDK tools plus a JDK) should work, but it is not
  tested here.

## Versions

| Piece | Version | Note |
| --- | --- | --- |
| Android Gradle Plugin | 9.4.1 | built-in Kotlin, new DSL |
| Gradle | 9.6.0 | wrapper |
| Kotlin (Compose plugin) | 2.2.10 | matches the Kotlin AGP ships |
| kotlin-stdlib | 2.3.21 | resolved: a library asks for it, the 2.2.10 compiler accepts it |
| KSP | 2.3.12 | own version line since 2.3 |
| Hilt | 2.60.1 | AGP 9 support since 2.59 |
| androidx.hilt navigation-compose | 1.4.0 | needs compileSdk 37 |
| Compose BOM | 2026.02.01 | Studio template; resolves to Compose UI 1.10.5, Material 3 1.4.0 |
| Navigation Compose | 2.10.2 | string routes for now |
| Lifecycle | 2.11.0 | |
| ktlint CLI | 1.8.0 | `android_studio` code style (see `.editorconfig`) |
| minSdk / targetSdk / compileSdk | 26 / 36 / 37 | task doc says compileSdk 36, see below |

These are the versions Gradle really resolved on the first green build (2026-11-20, checked
with `buildEnvironment` and `:app:dependencies`).

Deviation from the task doc: `compileSdk` is 37, not 36. Current Compose and `androidx.hilt`
artifacts require 37. `targetSdk` stays 36 as asked. Logged as question #12 in
`../docs/questions-android.md`.

## Build and run (Windows, PowerShell, from this folder)

```powershell
.\gradlew.bat assembleDebug        # debug APK (applicationId ai.nasken.thoughtlog.debug)
.\gradlew.bat testDebugUnitTest    # ViewModel tests (JVM)
.\gradlew.bat lintDebug            # accessibility + i18n lint as errors
.\gradlew.bat ktlintCheck          # code style
.\gradlew.bat ktlintFormat         # fixes most ktlint findings
```

Green means all four pass: `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `ktlintCheck`.

Instrumented tests (need one running emulator):

```powershell
adb uninstall ai.nasken.thoughtlog.debug    # needed on API 26, harmless elsewhere
.\gradlew.bat connectedDebugAndroidTest
```

On the API 26 emulator the test runner cannot install over a copy of the app that is
already there, so uninstall first. Then check the number of tests in
`app\build\reports\androidTests\connected\debug\index.html`: Gradle prints
`BUILD SUCCESSFUL` even when no test ran.

The app must start on API 26 and on API 36 (DoD).

Manual accessibility pass on each screen (DoD): TalkBack reads every control in order, font
size 200% shows no clipped text, contrast passes, every tappable control is at least 48 dp.

## Package map

```
ai.nasken.thoughtlog
  ThoughtLogApp          @HiltAndroidApp
  MainActivity           @AndroidEntryPoint, FLAG_SECURE, hosts the NavHost
  ui/theme               Material 3 theme (Studio template; tokens.json comes in C1)
  ui/components          shared widgets (PrimaryButton: 48 dp minimum)
  ui/navigation          Routes + ThoughtLogNavHost
  feature/onboarding     placeholder screen
  feature/lock           placeholder screen
  feature/journal        JournalViewModel (+ JournalUiState), JournalScreen
  data/model             JournalEntry
  data/repository        EntryRepository (interface), InMemoryEntryRepository
  data/local             InMemoryEntryStore (milestone D replaces it with private storage)
  data/remote            ThoughtLogApi placeholder (generated from OpenAPI in C4)
  security               ScreenSecurity (FLAG_SECURE helper)
  di                     AppModule (Hilt bindings)
```

`data/model` is one folder more than the task doc's layout; it keeps the entity out of the
repository package so storage and API code can both use it.

## Known placeholders

- Strings are English only and not reviewed by the content/persona owner yet.
- Onboarding and Lock screens have no real logic.
- Release signing is a milestone E topic. The Android job in CI is still a placeholder.

Test line to run the android CI job once. Not to be merged.
