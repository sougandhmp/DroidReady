# DroidReady

Android interview preparation app: Kotlin, Compose, Material 3, Navigation 3, Hilt, Room,
DataStore, Retrofit, WorkManager. One Gradle module (`:app`). `README.md` describes the
features, content sync and database rules; read it before changing any of those.

## Commands

```sh
./gradlew :app:testDebugUnitTest                  # unit tests
./gradlew :app:koverHtmlReportDebug               # coverage: app/build/reports/kover/htmlDebug/index.html
./gradlew :app:koverLogDebug                      # coverage percentage in the terminal
./gradlew :app:lintDebug :app:assembleDebug       # lint and build
./gradlew :app:assembleRelease                    # R8 build
./gradlew :app:compileDebugAndroidTestKotlin      # check that instrumented tests compile
```

Ask before running `:app:connectedDebugAndroidTest`: it uninstalls the app, with its data,
from the target device. If more than one device is connected, use an emulator unless told
otherwise.

## Clean Architecture

```
core/          plain Kotlin helpers (Markdown, highlighting) and Hilt qualifiers
domain/        model/, repository/ (interfaces), usecase/
data/          remote/, local/, preferences/, repository/, device/, reminder/, sync/
presentation/  one folder per screen, plus components/, navigation/, theme/, mvi/, widget/
di/            Hilt modules
```

Dependencies point inwards: `presentation -> domain <- data`. `ArchitectureTest` checks
the main import rules. Don't weaken it to make a change pass.

### Domain is pure Kotlin

- Allowed: the Kotlin standard library, JVM `java.*`, coroutines and `Flow`, and
  `javax.inject.Inject`.
- Not allowed: `android.*`, `androidx.*`, Dagger or Hilt, Retrofit, OkHttp, Room,
  DataStore, serialization annotations, or anything from `data`, `presentation` or `di`.
- Anything from the platform (network state, speech, reminders, time) is an interface or
  function type in `domain`, implemented in `data` or `presentation`.
- A use case does one thing, is named `VerbNounUseCase`, and exposes `operator fun invoke`.
- ViewModels call use cases, never repositories or data sources. The existing `Narrator`
  interface, which ViewModels use directly, is an exception: don't add more.

### Data

- The UI reads content only from Room. The repository is where errors become domain types.
- Entities and DTOs stay in `data`. Map them to domain models before they leave.
- Never swallow `CancellationException`.
- The database holds user data: raise the version, write a migration, keep the exported
  schema in `app/schemas`, and never use destructive migration.

## MVI

### One class per file

Each screen folder has:

| File | Contents |
|---|---|
| `FooUiState.kt` | `data class FooUiState`: everything the screen draws, immutable |
| `FooAction.kt` | `sealed interface FooAction`: what the user or UI did |
| `FooEvent.kt` | `sealed interface FooEvent`: one-time things the UI must do once |
| `FooViewModel.kt` | takes actions, calls use cases, updates the state |
| `FooScreen.kt` | stateless: `FooScreen(state: FooUiState, onAction: (FooAction) -> Unit)` |

- State goes down, actions go up. `onAction` is the only way into a ViewModel.
- Expose `StateFlow<FooUiState>`; keep the mutable flow private. Change state only with
  `update`/`reduce` and `copy`.
- Collect with `collectAsStateWithLifecycle()`.
- Composables hold only UI state, such as scroll position or whether a menu is open. Use
  `rememberSaveable` for anything the user would miss after rotating.
- A screen with nothing to configure still needs no empty `Event` file: add it with the
  first event.

### One-time events: Google's approach

Google [strongly recommends](https://developer.android.com/topic/architecture/recommendations)
not sending events from a ViewModel to the UI
([UI events guide](https://developer.android.com/topic/architecture/ui-layer/events)).
A `Channel` or `SharedFlow` doesn't guarantee delivery when the ViewModel outlives the UI.

- **Never** use `Channel`, `SharedFlow` or a callback to send events out of a ViewModel.
- Handle the event in the ViewModel and put the result in the UI state.
- When the UI must do something once (message, link, navigation decided by business
  logic), keep it in the state until the UI reports that it handled it.
- Navigation that needs no business logic is UI logic: handle the tap with a callback from
  the screen to the navigator, without a round trip through the ViewModel.
- If a state value triggers navigation and the screen stays in the back stack, make sure
  returning to it doesn't navigate again.

`FooEvent` is its own sealed interface, and the state holds a queue so that one event
can't overwrite another:

```kotlin
// presentation/mvi/PendingEvent.kt
data class PendingEvent<out E>(val event: E, val id: String = UUID.randomUUID().toString())

// FooEvent.kt
sealed interface FooEvent {
    data class OpenLink(val url: String) : FooEvent
}

// FooAction.kt
sealed interface FooAction {
    data object ReportClicked : FooAction
    data class EventHandled(val id: String) : FooAction
}

// FooUiState.kt
data class FooUiState(val events: List<PendingEvent<FooEvent>> = emptyList())

// FooViewModel.kt, inside onAction
FooAction.ReportClicked ->
    reduce { copy(events = events + PendingEvent(FooEvent.OpenLink(reportUrl))) }
is FooAction.EventHandled ->
    reduce { copy(events = events.filterNot { it.id == action.id }) }
```

The UI handles the first event while the screen is visible, then reports it:

```kotlin
// presentation/mvi/HandleEvent.kt
@Composable
fun <E> HandleEvent(pending: PendingEvent<E>?, onHandled: (String) -> Unit, handle: suspend (E) -> Unit) {
    if (pending == null) return
    val owner = LocalLifecycleOwner.current
    val currentHandle by rememberUpdatedState(handle)
    val currentOnHandled by rememberUpdatedState(onHandled)
    LaunchedEffect(pending.id, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            currentHandle(pending.event)
            currentOnHandled(pending.id)
        }
    }
}
```

### Existing screens don't follow this yet

The current code uses `State`, `Intent` and `Effect` in the ViewModel file, and
`MviViewModel` sends effects through a `Channel`. `PendingEvent` and `HandleEvent` don't
exist yet.

- New screens follow the rules above. Create the two shared files, and a base class
  without a `Channel`, with the first one. Don't copy the old pattern.
- A small fix may keep a screen's current names and structure.
- Adding or changing a one-time event means migrating that whole screen first: files,
  names, events and tests. Never leave one screen half in each pattern.
- Don't migrate other screens unless asked.

## Hilt

- Use constructor injection. Bind interfaces with `@Binds` in `di/BindingModule`; use
  `@Provides` only for types from libraries or for values.
- Don't create dependencies by hand in production code, and don't use service locators.
- Inject dispatchers with `@IoDispatcher` and `@DefaultDispatcher`, and time with `Today`
  or `TimeSource`. Don't hardcode them in a class you want to test.
- Scope as `@Singleton` only what must be shared. `Narrator` is unscoped on purpose.
- A ViewModel that needs its navigation key uses assisted injection:
  `@HiltViewModel(assistedFactory = ...)` with `@AssistedInject`.

## Navigation and layout

- Keys are `@Serializable` types in `presentation/navigation/Keys.kt`; the logic is in
  `NavigationState.kt`.
- Navigation 3 keeps each entry's content, so a plain value captured by an entry goes
  stale. Pass changing values as `State` and read them inside the entry.
- Support phones and tablets: check narrow, wide and short windows. Use the width helpers
  in `components/AdaptiveLayout.kt`.
- Don't lock orientation or add `android:configChanges`.

## UI

- Put user-visible text in `strings.xml`. Use theme colours, and add new colour pairs to
  `ContrastTest`.
- Controls need a 48 dp touch target and a screen reader description.

## Testing

**Every change in behaviour comes with unit tests in the same change.** A bug fix starts
with a test that fails without the fix.

### Coverage

- Goal: **at least 90% line coverage**, for the project and for every class you add or
  substantially change.
- Latest figure: **87.2% on 2026-11-27** (all tests passing), below the goal. Report the figure before and
  after your change, and don't lower it.
- The build doesn't enforce a minimum yet.
- Coverage counts only code that JVM tests can run. The exclusions are in the `kover`
  block of `app/build.gradle.kts`: composables, generated code, DI modules and Android
  system classes. Ask before adding one. Never exclude code just to raise the number.
- Keep logic out of excluded classes, so that it can be tested. For example, `Passages.kt`
  and `SpeechText.kt` are separate from the Android speech class.
- The largest gaps are in `presentation`: `ReaderCards.kt`, `DroidReadyRoot.kt`,
  `Type.kt` and other UI files. `DroidReadyDatabase` needs a device, so its
  migrations are tested in `androidTest`.

### How to write tests

- New tests use JUnit 5 and `kotlinx-coroutines-test`, with `MainDispatcherExtension` and
  `@TempDir`. Older tests use JUnit 4 and run through the Vintage engine; move one to
  JUnit 5 when you rework it. Instrumented tests stay on JUnit 4.
- **Prefer parameterized tests.** When cases differ only in input and expected result,
  write one `@ParameterizedTest` with a table (`@CsvSource`, `@EnumSource` or
  `@MethodSource`, named with `case()` from `Cases.kt`). Each row must be able to fail
  for its own reason. Keep a separate `@Test` for a distinct story, such as a sequence
  of steps. Don't merge unrelated behaviour to lower the number of tests.
- Use hand-written fakes (`app/src/test/java/com/smp/droidready/Fakes.kt`). Ask before
  adding a mocking or testing library.
- ViewModels: send actions, assert on state, including pending events and their removal.
- Test success, failure, empty and boundary cases, and restoring after process death
  where a ViewModel uses `SavedStateHandle`.
- Test behaviour through public APIs. Don't write tests that only execute lines.
- Put device-only behaviour (Room migrations, widget layouts) in `androidTest`.

## Before saying a task is done

1. Unit tests, lint and the debug build pass.
2. Coverage was checked, and you reported it.
3. For navigation, serialization, DI or dependency changes, the release build passes.
4. For visible changes, check on an emulator, or say that you didn't.
5. `README.md` is updated if features or architecture changed.

Commit or push only when asked.

## Agents

In `.claude/agents/`:

| Agent | Use it to |
|---|---|
| `feature-developer` | build a feature through all layers, with its tests |
| `unit-test-writer` | add tests and close coverage gaps |
| `architecture-reviewer` | check a change against these rules, without editing |
