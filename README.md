# DroidReady

Android interview preparation. Study content comes from the
[DroidReady-Content](https://github.com/sougandhmp/DroidReady-Content) repository, so it
changes without an app release.

## Architecture

Clean Architecture with MVI, in one Gradle module, with Hilt for dependency injection.

```
core/          plain Kotlin shared helpers: Markdown parser, Hilt qualifiers
domain/        models, repository interfaces, use cases (no Android code)
data/          remote (Retrofit), local (Room), preferences (DataStore),
               repository implementations, sync (WorkManager)
presentation/  one folder per screen: XViewModel.kt (state, intents, effects) and XScreen.kt
di/            Hilt modules
```

`ArchitectureTest` fails the build's tests if a layer imports one it must not.

**MVI:** a screen sends an intent, the ViewModel runs use cases and reduces a new state,
and the screen draws it. Navigation is sent as a one-off effect. Screens receive only
`state` and `onIntent`; `navigation/DroidReadyRoot.kt` connects them to ViewModels.

## Features that use the phone

- **Daily reminder:** `data/reminder`, a chain of one WorkManager request per day aimed at
  7:30 pm. Android may deliver it later to save battery.
- **Wi-Fi only:** automatic syncs wait for an unmetered network. A check the user asks
  for, and the very first download, run on any network.
- **Interview date:** while it is today or later, Daily 5 picks from the weakest topics
  first (`WeakTopicsUseCase`).

## Study features

- **Tracks:** filter chips come from the `tracks` in the content, so a new value (such as
  a company set) needs no app update. The quiz can be narrowed to a track until the first
  answer, and starts on the track chosen on the topic page.
- **Question details:** why it's asked, the common mistake, a follow-up, a code sample and
  a "Last reviewed" date, each shown only when the content has it. The content build sets
  that date to the day the question last changed; it is not a record of a fact check.
- **Quiz notes:** after an answer, quiz questions also show why they're asked and the
  common mistake.
- **Report a problem:** opens a pre-filled GitHub issue containing only the question.
- **Code blocks:** `core/code/SyntaxHighlighter.kt`, with copy and wrap controls.
- **Widget:** `presentation/widget`, "Question of the day".
- **Colour contrast:** `ContrastTest` checks both themes. Add new colour pairs to it.

## Content sync

1. At launch, and daily in the background, fetch `version.json`.
2. If its version is higher than the one saved in DataStore (or the database is empty),
   download `questions.json` and verify its SHA-256.
3. Replace the content tables in one Room transaction, then save the version.

The UI reads only from Room. User state (`question_state`: bookmarked, mastered, last
reviewed) is a separate table that content updates never touch. Settings, streaks, quiz
totals and checklists are in DataStore.

**Changing the database:** it holds user data. Raise the version, write a Room migration
and keep the exported schemas in `app/schemas`. Don't use destructive migration.

## Build and test

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest   # uninstalls the app afterwards
```

The content address defaults to GitHub Pages. Override it with
`-PcontentBaseUrl=https://example.com/path/`.
