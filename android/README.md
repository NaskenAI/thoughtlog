# ThoughtLog - patient Android app

Task Set 1 so far: the project skeleton (milestone A), the navigation shell (task C2), the
design system (task C1), onboarding (task C3), the local database (task D2), and the Journal
home with the Write screen (task D3).
Everything here is synthetic; no real patient data, no secrets.

## What is in here

- Single-activity app, Jetpack Compose + Material 3, MVVM with `StateFlow`, Hilt for DI.
- Flow: Onboarding (six steps, see "Onboarding") -> the three tabs Journal, Summaries and Me.
  Help opens from the top app bar of every step and every tab. Onboarding runs on fakes, and
  every launch starts at Welcome. The Lock screen is a placeholder that nothing opens until
  task D1; Summaries and Me show their empty states.
- Journal: the entries under their days, newest first. New entry opens the chooser, Write
  opens the Write screen: a full-screen editor with the day and time of the entry, a mood,
  "Keep private" and the limit of 10,000 characters (see "Journal home and Write screen").
  Entries and the unsaved draft are kept in a Room database in the app's private storage (see
  "Local storage").
- Security already on: `FLAG_SECURE` on the window, `allowBackup=false`, backup and
  data-extraction rules that exclude everything (tested since task D2).
- Quality gates: `lint.xml` makes four accessibility checks and two hard-coded-text checks fail the
  build (they look at XML layouts and View code; Compose screens are checked by hand, see below),
  ktlint runs from Gradle, unit tests run on the JVM and instrumented tests run on the
  emulator. How many there are after each task, and what they cover, is in "6. Tests for
  each layer".
- How the parts fit together and the accessibility plan: the two sections after "Package map".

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
| Compose BOM | 2026.02.01 | Studio template; resolves to Compose UI 1.11.2, Material 3 1.4.0 |
| Navigation Compose | 2.10.2 | type-safe routes (`@Serializable` objects) |
| Kotlin serialization plugin | 2.2.10 | the Kotlin version; needed for the typed routes |
| kotlinx-serialization-core | 1.7.3 | the version Navigation 2.10.2 already resolves |
| Lifecycle | 2.11.0 | |
| Room | 2.8.5 | `room-runtime` and `room-compiler` (KSP), since task D2; brings androidx.sqlite 2.6.2 |
| ktlint CLI | 1.8.0 | `android_studio` code style (see `.editorconfig`) |
| minSdk / targetSdk / compileSdk | 26 / 36 / 37 | task doc says compileSdk 36, see below |

These are the versions Gradle really resolved on the first green build (2026-11-20, checked
with `buildEnvironment` and `:app:dependencies`). The Compose row was corrected in task C1
(`:app:dependencies`, 2026-12-18). Room came in with task D2 (`:app:dependencies` before and
after, 2026-12-22): it moved one library that was already there,
`androidx.annotation:annotation-experimental`, from 1.4.1 to 1.5.0, and no other version.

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
`BUILD SUCCESSFUL` even when no test ran. Since task D2 `testOptions` in
`app/build.gradle.kts` has `animationsDisabled = true`, which asks Gradle to switch the
emulator's animations off for these tests.

The app must start on API 26 and on API 36 (DoD).

Manual accessibility pass on each screen (DoD): TalkBack reads every control in order, font
size 200% shows no clipped text, contrast passes, every tappable control is at least 48 dp.

## Package map

```
ai.nasken.thoughtlog
  ThoughtLogApp          @HiltAndroidApp
  MainActivity           @AndroidEntryPoint, FLAG_SECURE, hosts the NavHost
  ui/theme               Material 3 theme from design/tokens.json (see "Design system")
  ui/components          shared widgets: PrimaryButton (48 dp minimum), ThoughtLogTopAppBar,
                         ThoughtLogBottomBar, EmptyState, and the C1 components
  ui/navigation          Routes (typed), TopLevelTab, ThoughtLogNavHost, TestTags
  feature/onboarding     the six steps (see "Onboarding"): a Screen each, a Route and a
                         ViewModel where the step has state; OnboardingScreen is their frame
  feature/lock           placeholder screen; nothing opens it until task D1
  feature/journal        the Journal home: JournalViewModel (+ JournalUiState), JournalScreen,
                         JournalDays (the entries under their days), JournalDates (how a
                         day and a time are written); the Write screen: WriteViewModel
                         (+ WriteUiState, TextStatus), WriteScreen, WriteDialogs
  feature/summaries      SummariesScreen (empty state)
  feature/me             MeScreen (placeholder sentence)
  feature/help           HelpScreen (crisis contacts as fixed text)
  data/model             JournalEntry, EntryDraft (the unsaved entry), EntryText (how the
                         10,000 limit counts); DataResult and DataError (what a call that
                         can fail gives back)
  data/repository        EntryRepository (interface), RoomEntryRepository; SignInRepository
                         and InviteRepository (interfaces) with their fakes for task set 1;
                         SignOut (the one way to sign out)
  data/local             the Room database (see "Local storage"): ThoughtLogDatabase,
                         EntryEntity and EntryDao, DraftEntity and DraftDao
  data/remote            ThoughtLogApi placeholder (generated from OpenAPI in C4)
  security               ScreenSecurity (FLAG_SECURE helper), DeviceLock (has the phone a
                         screen lock?)
  di                     AppModule (Hilt bindings), DatabaseModule (builds the database)
```

`data/model` is one folder more than the task doc's layout; it keeps the entity out of the
repository package so storage and API code can both use it.

## Design system

- Tokens: `design/tokens.json` (owner: Dimple) becomes `DesignTokens.kt` at build time (a
  task per build type in `app/build.gradle.kts`, for example `generateDebugDesignTokens`). The
  file is generated, never edited: change the tokens and build again.
- Theme (`ui/theme`): `ThoughtLogTheme` builds the light and dark Material 3 colour schemes,
  the type scale, the shapes, `Spacing` and `Sizes` from the tokens. The two colours Material
  has no slot for (`help`, `warningContainer`) are in `ThoughtLogTheme.extraColors`. No
  dynamic colour.
- Fonts: Noto Sans and Noto Sans Kannada are bundled (`res/font`). On Android 8 and 9 Kannada
  is drawn with the phone's own Kannada font (row 22 of `../docs/questions-android.md`).
  The font family is built once and kept while the app runs (`appFontFamily` in `Type.kt`).
  Android never frees a typeface once it has made a weight of it, so a new typeface for
  every start of the screen (a rotation is enough) would take about 1 MB each time.
  `ThemeFontTest` checks that a second start gets the same family.
- Components (`ui/components`): the ones task set 1 uses, from design doc section 3: top app
  bar, bottom bar, New entry button, entry card, mood chip, day header, entry chooser sheet,
  label badge, notice banner, confirmation dialog. Each has a light and a dark preview. The
  only sizes typed in are in `ComponentSizes.kt`; everything else comes from the theme.
- Gallery: a debug build has a second launcher icon, "Components". It shows every component,
  with switches for the dark theme and 200% font. It lives in `src/debug`, so release builds
  do not have it. `ComponentGalleryTest` checks every gallery section in light and dark at
  100% and 200% font: no cut-off text, no word broken unless its text asks for hyphens (the
  tab label), touch targets of at least 48 x 48 dp. The test cannot see the hyphen itself:
  the Android 8 emulator draws none (row 24 of `../docs/questions-android.md`).

## Onboarding (task C3, design doc section 4)

- Six steps in one nested navigation graph: Welcome, Sign in, Invite code, How ThoughtLog
  works, Participant notice, Set app lock. The top app bar says "Step n of 6"; the step's name
  is a heading in the content, where it can wrap at 200% font. Back goes to the step before,
  Back on Welcome leaves the app, Help opens from every step. After step 6 comes the Journal,
  and the six steps are gone from the back stack.
- Every launch starts at Welcome: no onboarding progress is stored yet. Task D2 stores the
  journal only. Task D1 (the lock) decides how the app starts; until then nothing opens the
  Lock screen (row 28 of `../docs/questions-android.md`).
- Sign in and the invite code run on fakes behind `SignInRepository` and `InviteRepository`
  (bound in `AppModule`). Test values: any well-formed email address gets a code; any 6
  digits except `000000` are accepted; the invite code `TEST2026` connects, `LINK2026` answers
  "already connected" with the design doc's example name, every other code is invalid.
  Accepting the notice is a fake too: nothing is sent or stored.
- The invite field keeps 8 letters and digits in upper case and shows them as XXXX-XXXX; a
  pasted code may have the hyphen or spaces. "Resend code" comes 30 seconds after a code was
  asked for; before that a line counts the seconds down.
- A code belongs to the address it was sent to. When the patient changes the email address, Sign
  in goes back to "Send code" at once: the typed code, its error and the wait are gone, the age
  box stays. `confirmCode` takes the address and the code together, and the fake refuses a code
  for another address than the one it last "sent" one to. After Android started the app anew the
  fake has sent none and accepts any address. An answer that comes late for an address (or a code)
  that is no longer on the screen changes nothing. "Resend code" clears the old code and its
  error.
- How ThoughtLog works: three cards that can be swiped; "Next" goes on without swiping. The
  texts are the design doc's, word for word. Card 3 ends with the product's own safety
  sentence; like the Help text it is only in `strings.xml`, and no test, comment or log
  repeats it.
- Participant notice: the text is a clearly marked placeholder ("[Placeholder] ..."), and so
  is the Privacy notice dialog. "Accept" turns on when the end of the notice is on screen.
  "Not now" clears the journal, signs out (the fake) and goes back to Welcome. When the phone
  cannot clear the journal, the patient stays signed in and on this step.
- Set app lock: a PIN of 4 to 6 digits, typed twice, and the fingerprint or face switch (only
  its state; task D1 adds the prompt and the lock itself). The PIN is never stored and never
  put in `SavedStateHandle`.
- The screen-lock notice (task D2): on a phone without a screen lock the Set app lock step
  begins with a notice that suggests setting one, because Android protects what the app
  stores with that lock. The step asks `DeviceLock` (Android's
  `KeyguardManager.isDeviceSecure`) when it opens and each time the patient comes back to
  it. Sandesh confirmed the sentence and its place (row 30).
- State: each step with fields has a ViewModel that writes them to `SavedStateHandle`, so they
  come back after a rotation and after Android ended the app in the background. The PIN is
  the exception: its two fields come back empty, on purpose. The card on show is kept by the
  pager's own saved state.
- Keyboard: a step's buttons stand under the scrolling content and above the keyboard
  (`imePadding()` in `OnboardingScreen`). For that the activity has
  `android:windowSoftInputMode="adjustResize"` in the manifest: Android then tells the app how
  high the keyboard is. On the Android 8 emulator (API 26) the keyboard test
  (`theButtonsStayAboveTheKeyboard`) fails without that line. The test is skipped where a
  hardware keyboard keeps the on-screen keyboard away. The Android 16 emulator reports one:
  there the test runs after `adb shell settings put secure show_ime_with_hard_keyboard 1`.
- Left out: the language choice on Welcome, until the Kannada strings exist (row 27). The
  wording the design doc does not give is in row 26; Sandesh confirmed it.
- After onboarding comes the Journal (see "Journal home and Write screen").

## Local storage (task D2)

- The journal is in a Room database, `thoughtlog.db`, in the app's private `databases`
  folder. Room puts it there by default, and the app writes journal data nowhere else. The
  app does not encrypt the file (decision D24): Android encrypts app storage on phones with
  a screen lock, and its sandbox keeps other apps out. That is why onboarding suggests a
  screen lock (see "Onboarding").
- Two tables. `entries`: `id` (a UUID made on the phone), `text`, `written_at` (the moment
  the entry is about), `is_private`, `mood_rating` (1 to 5, or empty), `created_at`,
  `updated_at`. `draft`: the one unsaved entry, at most one row; the Write screen writes it
  since task D3. All times are UTC epoch milliseconds. What sync needs comes with task D5.
- `EntryRepository` is still the only door. `RoomEntryRepository` stands behind it
  (`AppModule`), and the JVM tests use fakes. Since task D3 a new entry gets its moment, its
  mood and "private" from the Write screen, and storing it removes the draft in the same
  database transaction: both happen or neither.
- The schema: `exportSchema` is on, and the build writes
  `app/schemas/ai.nasken.thoughtlog.data.local.ThoughtLogDatabase/1.json`. The file is in git.
  A later change to a table: raise `version`, add a `Migration` to the builder in
  `DatabaseModule`, commit the new JSON file, and test the migration against both files (that
  needs `room-testing`, which is not added yet). There is no destructive fallback: a version
  without a migration fails, it never empties the journal. A damaged file does: Android's
  default (`SupportSQLiteOpenHelper.Callback.onCorruption`) deletes it, and until task D5
  uploads entries the phone has the only copy. Keeping the damaged file is on the list in
  `../docs/android-next.md`.
- Sign-out clears the journal (spec FR-P-06). `SignOut` is the one way to sign out: it deletes
  all entries and the unsaved draft in one transaction and only then signs out. If the phone
  cannot delete them, nobody is signed out. The PIN (task D1) and the tokens (task D5) are
  cleared there too when they exist. `SignOutFlowTest` saves an entry, starts the app's screen
  again, takes "Not now", signs in again and finds an empty Journal.
- Nothing is backed up or moved to another phone (decision D25). `android:allowBackup` is
  false, and both rule files exclude every domain: `backup_rules.xml` for Auto Backup on
  Android 8 to 11, `data_extraction_rules.xml` for cloud backup and device transfer on
  Android 12 and later. Since D2 they also name the four `device_` domains (the storage that
  can be read before the first unlock); the app keeps nothing there. `BackupRulesTest` reads
  the flag, the manifest and both rule files from the installed app. It does not run a
  backup or a transfer.
- `LocalStorageTest` saves one entry in the real app and then reads the app's files. The
  only SQLite file in the private folder, the device-protected folder and the app's external
  folders is `thoughtlog.db`, and the entry text is in no file outside the `databases`
  folder. That covers `shared_prefs` and `files/datastore`; the app has neither yet. Since
  task D3 a third test types a text on the Write screen without saving it: the draft is in
  the `databases` folder and in no other file. Sign-in tokens (task D5) and the PIN hash
  (task D1) do not exist yet.
- To try it: save an entry, close the app from the recent-apps screen, open it again and go
  through the six steps. The entry is on the Journal. (The steps come again because no
  onboarding progress is stored yet.)
- Debug builds have `StoredDataEntryPoint` (`src/debug`), a Hilt entry point that hands the
  database to `ClearStoredDataRule`. It cannot stand next to the tests: Hilt builds the app's
  object graph when the app is compiled, so only code of the app can hand out its objects. A
  release build does not have it.

## Journal home and Write screen (task D3, design doc sections 5 and 6.1)

- Journal home: the entries under their days, newest first. A day's header stays at the top
  while its entries scroll under it: "Today · 2 entries", "Yesterday · 1 entry", then the date
  as Android writes it for the phone's language. A card shows the time and "Typed", two lines
  of the text, the mood and "Private" when they are set. A card has no tap action until task
  D4 brings the entry detail; for TalkBack it is one item. An empty journal shows the
  sentence of design doc section 13. When the phone cannot read the entries, the Journal shows
  "We couldn't open your journal. Close ThoughtLog and open it again." in place of the list
  (row 31). It does not say that the journal is empty then, and New entry stays.
- New entry is the extended button at the bottom. It shrinks to the round button while the
  list scrolls down and gets its words back on a scroll up. It opens the chooser, which shows
  only Write in task set 1.
- Write: a full screen without the tab bar. Close and the phone's Back ask "Discard this
  entry?" when there is text. Save is on once there is text and goes back to the Journal,
  which says "Saved". Under the bar stands the day and time the entry is about; "Change"
  opens Material's date picker and then its time picker. A day after today cannot be chosen,
  and a time later than now is not taken. Above the keyboard: Mood (five words, and "No
  mood" to take it off again) and "Keep private".
- The limit of 10,000 characters (`EntryText`): the app counts Unicode code points of an NFC
  copy of the text, as the API does (row 2 of `../docs/questions-android.md`), so a letter
  typed with a separate accent counts once. The text in the field is never changed while it
  is typed. A counter shows for the last 500 characters. Over the limit Save is off and one
  sentence says by how much. The entry is saved in NFC.
- The unsaved draft (spec FR-P-12): what is typed, with the chosen moment, the mood and
  "Keep private", goes to the `draft` table every 3 seconds and when the screen is left.
  Save and Discard remove it. It comes back when Write is opened again, also after the app
  was closed.
- State: `WriteViewModel` holds the typed text in a `TextFieldState` and the rest in
  `WriteUiState`. The text survives a rotation in the ViewModel and anything else through the
  draft in the database; only the open dialog and the day chosen in the date picker go to
  `SavedStateHandle`. `JournalViewModel` keeps "the chooser is open" there.
- Dates and times follow the phone: its language, its time zone and its 12 or 24 hour
  setting (`JournalDates.kt`). The clock comes from Hilt (`DatabaseModule`), so tests set the
  time and the time zone.
- To try it: go through the six steps, tap New entry and Write, type, tap Save. Then type
  again without saving, close the app from the recent-apps screen and open it again: after
  the six steps the entry is on the Journal, and the typed text is behind New entry and
  Write.
- Known gaps:
  - No dialog is checked at 200% font by a test (row 37): a dialog is a window of its own and
    takes its font size from the phone, not from a test. The discard dialog, the mood dialog
    and Material's date picker and time picker were looked at in pictures from the emulator
    with its own font size at 200%. The titles "Select date" and "Select Time" are
    Material's own English words.
  - On a small phone (360 x 640 dp) at 200% font an open keyboard leaves the text no room:
    the title in the bar takes two lines, and so does the tool row once a mood is chosen.
    There the page under the bar scrolls and the text field keeps two lines (`WritePage` in
    `WriteScreen.kt`), so the tool row is not above the keyboard there. `WriteLargeFontTest`
    shows it in a frame of 360 x 316 dp, the room worked out for such a phone. It is not
    tried with a real keyboard.
  - Sandesh asked for three things that come with a small follow-up of this task: a sentence
    when the phone could not store the entry (row 31; until then the typed text stays on the
    screen and nothing is said), the line "Never used in summaries or shared" when Keep private
    is turned on (row 33), and a hint on the Journal for an unsaved entry with the button
    "Continue writing" (row 36).
  - "Saved" is not shown a second time when the phone is turned while it shows.
  - Between tasks D3 and D4 the app cannot delete or open an entry.
- Left out, although design doc section 5 shows it (row 32): search, pull to refresh,
  long-press on a card, multi-select; photo, voice and PDF in the chooser. The "Waiting to
  upload" chip and the offline wording of "Saved" come with task D5 (row 38). The wording
  the design doc does not give is in row 33; Sandesh confirmed it.

## How the app is put together (milestone B walkthrough)

This is the proposal for the milestone B walkthrough with Sandesh and the team.
**Today** is what the skeleton does now. **Proposed** is a rule for a later task, named in
brackets, for example "(C2)". The walkthrough was held on 14 December 2026: what was agreed,
and what is still open, is under "Agreed at the walkthrough".

### 1. Layers and data flow

```
action:  Screen -> ViewModel -> Repository -> Room (data/local) or API client (data/remote)
state:   Screen <- StateFlow<UiState> <- ViewModel <- Flow <- Repository
```

- A ViewModel holds one screen's state and logic. It survives rotation.
- A Flow is a stream of values over time. A `StateFlow` is a Flow that always has a current
  value, so a screen can draw at any moment.
- A repository is the class that fetches and stores data for the rest of the app.

The rules:

- A screen is a stateless composable (a Compose UI function): it gets state and callbacks and
  keeps nothing itself. `XxxRoute` connects it to its ViewModel.
- A ViewModel talks only to repository interfaces: no Room, no Retrofit, no `Context`.
- A repository is the only door to data. It returns app models from `data/model`.
- Room entities and API classes stay inside `data/`. Mappers (small functions at the edge) turn
  them into `data/model` classes.
- Hilt (the dependency injection library: it hands each class the objects it needs) binds each
  interface to its implementation in `di/`.
- Today: the journal feature follows these rules (`JournalRoute` / `JournalScreen`,
  `JournalViewModel`, `EntryRepository`, `AppModule`). Since task D2 there are Room entities
  (`EntryEntity`, `DraftEntity`) and one mapper (`toModel()` in `RoomEntryRepository`). There
  are no API classes yet.
- Proposed: the same rules for every feature (C2, C3, D2 to D5).

Worked example, today's code: the patient taps Save.

1. `WriteScreen`: the Save button calls its `onSave` callback.
2. `WriteRoute` has connected `onSave` to `WriteViewModel.save()`.
3. `save()` does nothing for blank text or text over the limit. Else it calls
   `repository.addEntry(...)` in a coroutine, with the text, the entry's moment, the mood and
   "private".
4. `RoomEntryRepository` puts the text into NFC and trims it, gives the entry a UUID and the
   time of now, and calls `EntryDao.insertAndClearDraft()`.
5. Room removes the draft and writes the row in one transaction. Its `observeAll()` Flow
   emits the new list of rows, and the repository turns them into `JournalEntry` objects.
6. When the save worked, the ViewModel sets `saved` in `WriteUiState`. `WriteRoute` sees it,
   goes back to the Journal and leaves a note for it ("an entry was saved").
7. `JournalViewModel` puts the entries under their days and sets the message; `JournalScreen`
   redraws: the entry is in the list, and the snackbar says "Saved".

| | Today | Later |
| --- | --- | --- |
| Storage | Room in the app's private storage (since D2) | sync with the server (D5) |
| Network | none | generated client (C4), real calls (D5) |

- Decided (D2, storage): no app-level encryption in this version, as the Android task document
  says (decision D24). Android's own storage encryption (on phones with a screen lock) and the
  app sandbox are relied on. Storage stays behind the repository interfaces, so the SQLCipher
  database of spec section 7 can be added later without touching screens. Task D2 built Room
  in private storage (point 13, agreed at the walkthrough): see "Local storage".

### 2. UI state and one-off events

- Today: each screen with state has one immutable `data class` (`JournalUiState`,
  `WriteUiState`). The ViewModel exposes it as a `StateFlow`; the Route reads it with
  `collectAsStateWithLifecycle()`. User actions go up as plain function calls (`onNewEntry`,
  `save`, `onMoodChosen`).
- Built in D3: a one-off event is state too. Example: after Save the design doc shows a
  snackbar "Saved". The ViewModel puts a message into the UI state; the screen shows it and
  calls `onMessageShown()`; the ViewModel clears it. Why: nothing is lost while the screen is
  in the background, and there is one source of truth. Android's guide says the same:
  ViewModel events should always result in a UI state update. (The message is taken away as
  soon as the snackbar ends or the screen is left, so it does not show a second time.)
- Built in C3: navigation after an action works the same way. The Route sees a state field
  (for example `signedIn`), navigates, and tells the ViewModel it is done
  (`onSignedInHandled()`).
- Built in C3 for the onboarding fields: state that must survive process death (Android stops
  the app in the background to free memory) goes through `SavedStateHandle`, a small store
  Android keeps for the ViewModel. The PIN never goes there. Built in D3: the open chooser
  and the open dialog of the Write screen go there too. The typed text of an entry does not:
  it is kept as the draft in the database, which also survives closing the app. The selected
  tab needs no code of ours: the navigation library saves its back stack, and with it the
  tab, by itself.
- Built in D3: the text being typed lives in a `TextFieldState` held by the ViewModel, next
  to the UI state, so the field shows every key at once.

```kotlin
// The pattern in short (the real classes have more fields). The message is an enum,
// because the words live in strings.xml. "SavedOffline" comes with task D5.
data class JournalUiState(
    val days: List<JournalDay> = emptyList(),
    val message: JournalMessage? = null, // null: nothing to show
)

enum class JournalMessage { Saved }

// In the ViewModel. The screen calls it after it has shown the snackbar.
fun onMessageShown() {
    message.value = null
}
```

### 3. Navigation

- Today (since C2 and C3): one `NavHost` (Navigation Compose 2.10.2) in `ThoughtLogNavHost`
  with type-safe routes, sixteen `@Serializable` objects in `Routes`. Onboarding is a nested
  graph with six steps (C3). After it comes the main area with a bottom bar (Journal,
  Summaries, Me); each tab is a nested graph. Help opens from the top app bar of every step
  and every tab and has no bottom bar. Since D3 Write opens above the Journal, also without
  the bottom bar. Back on Help returns to where it was opened, Back on
  Summaries or Me goes to Journal, Back on Journal leaves the app.
- Agreed (point 1) and built in C2: Navigation Compose with type-safe routes, as the task doc
  names it. A route is a `@Serializable` object or data class, so a wrong argument fails at
  compile time. It needs the Kotlin serialization plugin, which the API client (C4) needs
  anyway.
- The alternative: Navigation 3, Google's newer and separate library (stable since November
  2025). For it: the idea is simple (the back stack, the list of open screens, is a plain
  list). Against it for this task set: tabs with their own back stacks and ViewModel scoping
  need extra code, and it adds new libraries. Screens only get callbacks (`onContinue`,
  `onUnlocked`) and never see the navigator, so a later move is a contained change.
- Graph: Onboarding (6 steps, built in C3) -> Main with a bottom bar: Journal, Summaries, Me
  (built in C2). Help from the top app bar on every step and every tab. Write is a
  destination outside the tabs, like Help, because the design doc draws it without the tab
  bar (built in D3). Entry detail goes inside the Journal tab (D4).
- Built in C2 (point 9): each tab is a nested graph. Switching tabs saves and restores the
  tab's state, so the selected tab and each tab's scroll position survive tab switches and
  rotation (question 1 in `../docs/questions-android.md`). After a rotation the bottom bar
  remembers its tab for the first frame.
- System back goes up one level (built in C2 for the tabs and Help). Built in D3: leaving
  Write with text asks first ("Discard this entry?"), for Close and for the phone's Back.
- Built in D3: a result goes back to the screen below as a note in that screen's saved state.
  Write sets "an entry was saved" on the Journal's back stack entry and pops itself; the
  Journal reads the note, shows "Saved" and takes the note away.
- Agreed (D1, lock): the lock is not a destination. An app-level lock state in `security/`
  decides whether the lock screen covers the app. After unlock the patient is where they were.
  Today the lock is a placeholder destination in the `NavHost`, and since C3 nothing opens it.
- No deep links in this task set. The design doc opens them only after unlock.

```kotlin
// sketch
@Serializable data object Journal

@Serializable data class EntryDetail(val entryId: String)

composable<EntryDetail> { EntryDetailRoute(onBack = navController::popBackStack) }

navController.navigate(EntryDetail(entryId = id))
```

### 4. How errors reach the screen

- Today (since D2): one failure path. `RoomEntryRepository` catches a database error on every
  call that stores, reads, deletes or clears (`android.database.SQLException`, for example
  when the phone is full) and gives `DataResult.Failure(DataError.Storage)`. The exception
  is not kept and not logged. Since D3: when a save fails, the Write screen stays as it is
  with the typed text; a draft that cannot be stored is tried again with the next autosave; a
  draft that cannot be read opens the screen empty. No message is shown for these yet. When
  the list cannot be read, the Journal says so in place of the list. All the sentences are in
  row 31 of `../docs/questions-android.md`. `require` in the repository guards programmer errors
  only.
- Proposed chain (D5): the data layer catches -> a typed error -> the ViewModel -> the UI
  state -> the screen shows the design doc's wording.
- Since D2 (the network errors: proposed for D5): repository functions that can fail return
  `DataResult<T>`: `Success(value)` or `Failure(DataError)`. `DataError` is a small closed
  set. Today it has one value, Storage; proposed for D5 are, for example, Offline, Timeout,
  Unauthorized, NotFound, Server, Unknown. Exceptions do not cross the repository line.
  `CancellationException` is always rethrown, because coroutines use it to stop work.
- Proposed (D5): the API sends RFC 9457 problem details (a standard JSON error body) with a
  stable machine code in its `code` field, for example `entry.not_found`. The codes are the
  ones in the backend's error registry (proposed in `../backend/README.md`, "HTTP plumbing").
  `data/remote` maps by `code` only and turns it into a `DataError`. It never reads `title` or
  other text to decide. The body text is never shown and never logged.
- Proposed (D5, D6): the ViewModel maps the error to a state from design doc section 13, for
  example the offline banner, "Waiting to upload", or "Couldn't upload yet. We'll keep trying."
  with Try now. The words live in `strings.xml`, exactly as the design doc has them.
- Proposed (D5): logs stay content-free: an error code and the `X-Request-Id` value at most.
  Never entry text, never an exception message (spec FR-P-82).

### 5. How the generated API client plugs in (C4)

- Today: `ThoughtLogApi` in `data/remote` is an empty placeholder. It goes away at C4.
- Proposed (C4): the Gradle build generates the Kotlin client from the committed OpenAPI
  document (Retrofit, OkHttp, kotlinx.serialization: spec section 7). It lands in the build
  folder. It is not committed and not edited, so it cannot drift from the document.
- Proposed tool (C4): the OpenAPI Generator Gradle plugin. The exact version and options are
  fixed at C4.
- Proposed (C4, D5): generated classes stay inside `data/remote`. One small hand-written
  wrapper per area (for example an entries remote source) is the only code that calls them.
  It adds the `Idempotency-Key` header (the entry's client UUID, the same on every retry, so
  the server never stores an entry twice), maps API classes to `data/model`, and turns HTTP and
  problem-details errors into `DataError`.
- Proposed (D5): repositories depend on the wrapper's interface, so tests use fakes and the UI
  never sees an API class.
- Proposed (D5): one OkHttp client from a Hilt module. An interceptor (code that runs on every
  request) adds the bearer token from a `TokenProvider` interface; the debug sign-in fills it,
  and tokens stay in memory. Plain HTTP to localhost only through a debug-only network
  security config; HTTPS only in release (FR-P-83).
- The OpenAPI document is `docs/openapi.yaml` (answered 2026-12-28, point 7). The web app's types
  are generated from the same document, with a CI check that fails when they are stale
  (`../web/README.md`), so it is one place for Android and web.

### 6. Tests for each layer

A JVM unit test runs on the PC, with no phone. An instrumented test runs on the emulator. A
fake is a small hand-written stand-in for a real class.

| Layer | What is tested | Kind of test | Runs on |
| --- | --- | --- | --- |
| ViewModel | every state and event | JVM unit, fake repository | CI, local |
| Repository, mappers, wrapper | mapping, errors, key on retry | JVM unit, fakes | CI, local |
| Room (D2) | DAOs, private storage, no backup | instrumented | emulator |
| Screens | `XxxScreen` with fixed state | Compose UI test | emulator |
| Navigation (C2) | tabs, Help from each tab, back | Compose UI test | emulator |
| Lock, storage (D1, D2) | timeout, lockout, PIN hash, FLAG_SECURE | instrumented | emulator |
| Accessibility | labels, touch targets, contrast | Compose UI test + checks | emulator |
| Whole flow | one path through the app | Compose UI test | emulator |

- Since milestone A and task C1 (the counts of then; the bullets below say what later tasks
  changed): `JournalViewModelTest` (10 JVM tests, a fake repository, kotlinx-coroutines-test) and
  `DesignTokensTest` (5 JVM tests: contrast pairs, colours, font names); `AppSmokeTest`,
  `JournalFlowTest`, `NavigationShellTest` (nine tests: tabs, Help, Back, rotation),
  `ThemeFontTest` (3), `StartWindowThemeTest` (2), `ComponentsTest` (6) and
  `ComponentGalleryTest` (1) on the emulator. The other rows are proposed.
- Since C3, on the JVM: `SignInViewModelTest` (15), `InviteCodeViewModelTest` (8),
  `ParticipantNoticeViewModelTest` (6) and `SetAppLockViewModelTest` (5). They use the
  onboarding fakes, a test dispatcher for the 30 seconds of the resend wait, and a second
  ViewModel on the same `SavedStateHandle` for process death. On the emulator:
  `OnboardingFlowTest` (10: the six steps to the Journal, the cards, New entry (until D3),
  Back, "Not now", the privacy notice, both invite errors, Help, rotation, the buttons above
  the keyboard) and `OnboardingScreensTest`
  (3: every step in light and dark at 100% and 200% font, the bar title in one line, "Accept"
  only after scrolling). `NavigationShellTest` and `JournalFlowTest` go through onboarding
  with the shared helper `completeOnboarding()`. `JournalLargeFontTest` (3) shows the Journal
  with its tab bar in a 360 x 640 dp frame at 200% font: the empty sentence and the last of
  five entries come clear of the New entry button (and, until D3, New entry brought the
  entry field back and gave it the focus).
- A press in a device test: a step's buttons stand above the keyboard and move with it, and a
  touch at a point can miss a button that moves. So the onboarding helper does every tap
  with `press()` (`Press.kt`), and `OnboardingFlowTest` does so for Next, Continue, Not
  now, Privacy notice and Close. `press()` checks that the control is on screen and enabled,
  then runs its click action, as TalkBack does. The tabs, Help, Back and New entry do not
  move with the keyboard and get a real touch (`performClick()`); so does "Send code" in the
  keyboard test, once the keyboard has stopped. Since D3 the two chips of the Write screen,
  which stand above the keyboard, get `press()`; Close, Save, Help and the line with the day
  are at the top and get a real touch.
- Since D2, on the JVM: `RoomEntryRepositoryTest` (11, over a fake DAO: the UUID, the times of
  a fixed clock, the trimmed text, the 10,000 limit, the mapping, delete, clear, and a database
  error on a write or a read that comes back as `DataError.Storage`) and `SignOutTest` (2: the
  journal goes first, and a failure signs nobody out). `JournalViewModelTest` has six more
  tests (the empty sentence waits for the database, a failed save keeps the text, a failed
  delete keeps the entry, a second Save during a save adds no second entry, a journal that
  cannot be read is not called empty) and
  `SetAppLockViewModelTest` three more (8: the screen-lock notice). On the emulator:
  `ThoughtLogDatabaseTest` (7: the order, every field, delete, the one draft, the clearing of
  both tables, both or neither, and entries and draft after the database was closed and its
  file opened again), `SignOutFlowTest` (1), `LocalStorageTest` (2) and
  `BackupRulesTest` (4), both described under "Local storage"; one more test in
  `OnboardingFlowTest` (11: the screen-lock notice) and in `JournalFlowTest` (2: an entry
  that was in the database before the Journal opened), and one more case in
  `OnboardingScreensTest` (the Set app lock step with the notice).
- Since D3 the app has 114 unit tests, and 85 instrumented tests on API 36 and 84 on API 26,
  where one font test does not apply. `ThemeFontTest` has one more test (4: the font family
  is built once for the app).
  New with D3, on the JVM: `EntryTextTest` (7: how the limit counts a letter with a separate
  accent, emoji and Kannada, and that the typed text is not changed), `JournalDaysTest` (4:
  the grouping by day on the phone's clock), `WriteViewModelTest` (30: the limit, Save, the
  mood, the day and time, the discard prompt, the draft every few seconds and when the screen
  is left, the draft after a new start, the saved state), `PhoneClockTest` (2) and
  `RoomEntryRepositoryTest` (now 17: NFC, the draft, a mood outside 1 to 5).
  `JournalViewModelTest` is rewritten for the new Journal (10: the days, midnight, a new time
  zone, the chooser, the "Saved" message, a journal that cannot be
  read); its old tests of the entry field, the cut at the limit and delete went with the
  walking skeleton. On the emulator: `WriteFlowTest` (15: the
  keyboard every time Write opens (see the next point), Save and "Saved", Close with and
  without text, the phone's Back, Discard, 10,001 and 10,000 characters, mood and private on
  the saved card, the two pickers, Help and back, a rotation, and an entry and the unsaved
  draft after the app's screen was closed and started again),
  `JournalHomeTest` (5: the day headers in order, the chooser with only Write, the chooser
  after a rotation and after Write, the button that shrinks), `WriteLargeFontTest` (5: four
  states of the screen at 100% and 200% font in a 360 x 640 dp frame, its discard dialog and
  its mood dialog at the font size of the test phone, the screen in the room an open
  keyboard leaves of that frame, and the time picker, which is as wide with the sentence
  about a time in the future as without it, as a clock face and as two fields to type
  into). `JournalLargeFontTest`
  (4) is rewritten for the new Journal, with a test for the sentence of a journal that cannot be
  read; `ThoughtLogDatabaseTest` has two more tests (9: the
  entry and the draft in one transaction, and the draft stays when the entry cannot be
  stored), `LocalStorageTest` one more (3: the draft text) and `ComponentsTest` one more (7:
  a card without a tap action). `OnboardingFlowTest` has one test less (10): "New entry moves
  the focus to the entry field" tested the walking skeleton's field. `NavigationShellTest`
  puts its 20 notes into the database itself. A restart in a device test closes the app's
  screen and starts it again; the app's process cannot be ended from a test that runs in it.
- Found on the Android 8 emulator (API 26) and fixed in `WriteScreen.kt`: the Write screen
  gives its field the focus when it opens, and that opens the keyboard. In 2 of 20 openings
  from the chooser the keyboard had not opened there after 4 seconds. The chooser sheet is a
  window of its own. The Route now also asks for the keyboard once its own window has the
  focus; after that the keyboard opened in 240 of 240 openings. Both numbers were measured on
  the branch of a later task, which has this screen too. The new `WriteFlowTest` test opens
  Write ten times, and each time the keyboard must show. It is skipped where the phone keeps
  the on-screen keyboard away. The two keyboard helpers of the device tests are in
  `Keyboard.kt`; `OnboardingFlowTest` keeps its own check of the setting and its
  `keyboardTop()`.
- Device tests share stored data since D2: one run uses one installed app with one database.
  `ClearStoredDataRule` empties every table before each test of a class that starts the real
  app. It stands outside the Compose rule (`order = 0`), so it runs before the app starts.
  A save or a delete now runs in the database, on another thread than the screen, and
  Compose's test clock does not wait for that thread: the tests wait for the result
  themselves (`JournalSteps.kt`).
- Proposed (C4, D5): the wrapper is tested against a mock web server; the idempotency key must
  be the same on a retry. Since C2 screens are found by test tags (`TestTags`).
- Proposed (D1): the lock tests use a fake clock; the PIN exists only as a salted hash.
- Decided (D2): no app-level encryption in this version (point 13), so the Room tests have no
  check of an encrypted database file.
- Proposed (C3): accessibility checks are switched on in Compose UI tests
  (`enableAccessibilityChecks()`). They need API 34 or newer, so the API 36 emulator. The
  manual TalkBack and 200% font pass stays. Not in yet: in C2 the library for them did not
  resolve together with the app's libraries (a Guava `listenablefuture` version conflict).
- New test libraries (mock web server, accessibility checks) are asked for in their own tasks.
- Today: CI runs `assembleDebug`, `testDebugUnitTest`, `lintDebug` and `ktlintCheck` on every
  pull request that touches `android/` or `design/` (the `android` job in
  `.github/workflows/ci.yml`). Emulator tests run locally with the command in this README,
  which is what the definition of done asks for. It also keeps the ground rule in the repo
  README, no cloud accounts: the spec's Firebase Test Lab would need one.
- Since C1: `ComponentGalleryTest` checks every component at 100% and 200% font, with no new
  library. A host-side screenshot tool can come later (row 25 of
  `../docs/questions-android.md`).

### To decide at the walkthrough

These were the open points before the walkthrough. The answers are in the next section.

1. Navigation Compose with type-safe routes, or Navigation 3?
2. One-off events as state (a message field and `onMessageShown()`): yes or no?
3. The typed text in a `TextFieldState` held by the ViewModel: yes or no?
4. The lock as an overlay above the app, not a destination: yes or no? (Sandesh)
5. `DataResult` and `DataError` for everything that can fail: yes or no?
6. The API client: OpenAPI Generator plugin, one hand-written wrapper per area: yes or no?
7. Where does the OpenAPI document live in the monorepo? One answer for Android and web.
   (Sumukha, Dimple; answered 2026-12-28: `docs/openapi.yaml`)
8. Emulator tests run locally, CI runs the four checks: yes or no?
9. The selected tab and each tab's scroll position survive tab switches and rotation: yes or
   no? (question 1)
10. Which screenshot-test tool (C1)?
11. Wording for failures that design doc section 13 has no sentence for, for example an edit
    or a delete that the server refuses, or a list that cannot refresh.
12. The gate text in the task doc says designs are written up under `docs/`; task B1 says this
    README. Which one?
13. Storage (D2): spec section 7 says SQLCipher with a Keystore-wrapped key; the Android task
    document says no app-level encryption in this version (decision D24). Which one holds?
    (Sandesh)

### Agreed at the walkthrough

Held on 14 December 2026 in the team meeting, with Sandesh and the team. These are the answers
as I noted them, by the numbers of the list above. Sandesh gave them.

1. Navigation Compose with type-safe routes. Navigation 3 is not used in this task set.
2. Yes: a one-off event is state (a message field and `onMessageShown()`).
3. Yes: the typed text lives in a `TextFieldState` held by the ViewModel (from D3).
4. Yes: the lock is an overlay above the app, not a destination (D1).
5. Yes: `DataResult` and `DataError` for everything that can fail.
6. Yes: the OpenAPI Generator plugin, with one hand-written wrapper per area (C4).
7. Answered 2026-12-28 (Sumukha and Dimple): `docs/openapi.yaml`. Android, web and CI read it
   from there; the command that writes it again is `uv run python -m poethepoet openapi` (pull
   request 44).
8. Yes: emulator tests run locally, and CI runs the four checks.
9. Yes: the selected tab and each tab's scroll position survive tab switches and rotation.
   The navigation shell (C2) is built this way.
10. Open. The screenshot-test tool is chosen in C1.
11. Open. The wording for failures that design doc section 13 does not cover is still needed.
    I ask Sandesh, who owns the design doc, for it (row 20 of `../docs/questions-android.md`).
    It is needed before task D5, the first task where such a failure can reach a screen.
12. This README is the place for the Android structure, as task B1 says. `docs/` can link to it.
13. No app-level encryption in this version, as the task document says (decision D24): Room in
    the app's private storage, behind the repository interfaces.

Also agreed: compileSdk 37 with targetSdk 36 and minSdk 26 stays (row 12 of
`../docs/questions-android.md`).

## Accessibility from the start (design doc section 15)

Each rule: how we build it, and how we check it. "Today" lines are true for the skeleton.

**1. TalkBack labels.** Every control names the action and its object.

- Build: a text button's visible text is its label. When the text does not name the object,
  add a content description. Icon-only buttons always get one from `strings.xml`. Decorative
  images get none.
- Today (D3): on the Write screen Close says "Close new entry" and Save says "Save entry";
  the line with the day says what a tap does ("Change date and time"), and so does the Mood
  chip ("Choose mood"). "Keep private" is read as a checkbox. An entry card is one item.
- Check: UI tests find controls by label (today `WriteFlowTest`); accessibility checks in UI
  tests (C2); a TalkBack pass for each pull request.

**2. 200% font.** Nothing is cut off; the layout reflows.

- Build: sp for text, dp for layout. No fixed heights around text. Rows that do not fit stack
  vertically. Cards grow.
- Today: the six onboarding steps and the Journal scroll, so they reflow. The Journal's list
  and its empty-state sentence end with free room as high as the New entry button plus the
  spacing above and below it, so on a small phone (360 x 640 dp) at 200% font the last line
  can be scrolled clear of the button. On the Write screen the text scrolls inside its field;
  the line with the day and the tool row go to a second line when they do not fit (see the
  known gaps under "Journal home and Write screen").
- Check: previews at font scale 2; the emulator with
  `adb shell settings put system font_scale 2.0` on a roughly 5-inch profile (for example
  Pixel 2, 1080 x 1920, with an API 36 image); screenshot tests later (C1).

**3. Contrast.** At least 4.5:1 for text, 3:1 for icons and borders, in both themes.

- Build (C1): colours come only from `design/tokens.json`; nothing is hard-coded. Dynamic
  colour (colours taken from the phone's wallpaper) is off since the tokens landed.
- Check: Dimple checks the pairings in her tokens proposal; a JVM unit test computes the
  contrast ratio of our theme's pairs and fails under the limit (C1); accessibility checks in
  UI tests.

**4. Touch targets.** At least 48 dp.

- Build: Material 3 controls keep 48 dp by default. Anything custom uses
  `minimumInteractiveComponentSize()`.
- Today: `PrimaryButton` sets a 48 dp minimum height.
- Check: accessibility checks in UI tests; the component gallery (C1).

**5. No meaning by colour alone.**

- Build (C1, D3): every status is an icon and a word (private, waiting to upload, failed).
  Errors are text.
- Check: review in the component gallery (C1) against design doc section 13.

**6. Reduced motion.**

- Build (C1): only Compose animation APIs, short fades and slides (150 to 250 ms, design doc
  section 3). With the system setting "Remove animations" on, Compose shows no motion.
- Check: switch the setting on in the emulator and walk the screens. A few effects may not
  follow the setting, so this stays a check by hand.

Rules of section 15 that come with later screens. Photo, voice and summary review are not in
this task set, so the rules are listed here and go into `docs/android-next.md` (E3):

- The record button is 72 dp.
- Voice recording shows a timer and a level meter, and announces "Recording" and "Stopped" to
  TalkBack.
- Photo capture gives spoken hints for page alignment when TalkBack is on.
- A statement row reads as one unit: its label, its text, then "Show my words, button".

What "from the start" means:

- These checks are in the pull request checklist from C1 on, and accessibility-checked UI
  tests come with the first real screens (C2, C3).
- Lint cannot see Compose screens (`lint.xml` checks XML and View code). So those UI tests are
  what makes an accessibility problem fail a build.
- Localisation rules already kept: all strings in `strings.xml`, dates in the device's format,
  40% room for Kannada.

## Known placeholders

- Strings are English only and not reviewed by the content/persona owner yet.
- Onboarding runs on fakes (sign in, invite code, accepting the notice), its notice texts are
  placeholders, and none of it is stored. The Lock screen has no real logic and nothing opens
  it. Summaries and Me show only their empty-state text.
- The Write screen says nothing when the phone could not store an entry or the draft: the
  typed text stays on the screen. The sentence for an entry comes with the small follow-up of
  task D3, together with the line under "Keep private" and the hint on the Journal for an
  unsaved entry (rows 31, 33 and 36 of `../docs/questions-android.md`). An entry cannot be
  opened, changed or deleted until task D4.
- Help shows the crisis contacts as fixed text. The call buttons that open the dialler, the
  clinic's own number, content from the server, the "help opened" count and the safety plan
  belong to the safety help screen, which is not in task set 1. They go on the list in
  `../docs/android-next.md` (task E3).
- Release signing is a milestone E topic.
