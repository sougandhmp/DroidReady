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

**Navigation:** Navigation 3. `navigation/Keys.kt` has one typed key for each screen, which
ViewModels receive through Hilt's assisted injection. Each tab keeps its own history in
`NavigationState.kt`. Screens read changing values from state, because Navigation 3 keeps
each screen's content once it is added.

**Tablets:** the navigation is a bottom bar or a side rail, depending on the window. In
windows at least 840 dp wide and 480 dp tall, a topic's questions and the Saved list stay
beside the chosen question. Questions opened from Home, search or a widget fill the window.

## Features that use the phone

- **Daily reminder:** `data/reminder`, a chain of one WorkManager request per day aimed at
  7:30 pm. Android may deliver it later to save battery.
- **Wi-Fi only:** automatic syncs wait for an unmetered network. A check the user asks
  for, and the very first download, run on any network.
- **Interview date:** while it is today or later, Daily 5 picks from the weakest topics
  first (`WeakTopicsUseCase`).

## Study features

- **Tracks and levels:** the content tags questions with `tracks` and a level. On Topic,
  a summary line ("9 of 14 questions") opens a filter sheet: one track, and any number of
  levels, each with how many questions it would show; a level with none is disabled.
  Active filters show as chips that remove themselves. The chosen levels go with the
  question opened (`QuestionKey.levels`), so stepping keeps to them. Practice shows track
  chips (`TrackFilter`); a quiz's track can change only before the first answer.
- **Question details:** why it's asked, the common mistake, a follow-up, a code sample and
  a "Last reviewed" date, each shown only when the content has it. The content build sets
  that date to the day the question last changed; it is not a record of a fact check.
- **Quiz notes:** after an answer, quiz questions also show why they're asked and the
  common mistake.
- **Go deeper:** the sections under an answer open one at a time or all at once. The
  "Show all details" setting on Profile opens them all.
- **Undo:** after rating a question, the bar restores the old rating and goes back. The
  last question in a list closes the screen, so it has no Undo.
- **Find the bug:** a quiz question with `bugLines` in the content is answered by tapping a
  line. Without them it is multiple choice.
- **Report a problem:** asks for a reason and optional details, then opens a pre-filled
  GitHub issue with those and the question.
- **First run:** until something is opened or studied, Home shows where to start and three
  optional setup steps, and an unused Saved tab shows only its empty state.
- **Read aloud:** study notes can be read with the phone's text-to-speech, in English, from
  the item in view. Code samples are only announced. It stops on leaving the notes or the
  app; there is no background playback.
  Profile sets its speed, pitch, English accent and whether code samples are announced,
  with a sample to try them. These don't change Android's TalkBack screen reader.
  While reading, a player at the bottom pauses and resumes, skips to the next or previous
  section (back goes to the start of the current section first) and changes the speed,
  which is saved like the Profile setting.
- **Study notes navigation:** a progress bar, "Jump to section" (every heading below the
  topic title, `reader/Sections.kt`) and "Pick up where you left off". The block at the top
  of the screen is saved per topic in preferences (`reading_positions`) once scrolling stops,
  and offered once when the notes open at the start. On windows 840 dp and wider, the
  topic's questions sit beside the notes.
- **Practice results:** each answer with right or wrong and, for wrong ones, the
  explanation; the topics with misses; and, after Daily 5, a quiz on the most-missed topic.
  The answers survive process death with the rest of the quiz.
- **Review:** questions marked "Still learning" have an orange dot in lists, and Home shows
  how many there are, linking to Saved.
- **Theme and text size:** Profile offers System, Light or Dark, and the same four text
  sizes as the notes' Aa menu.
- **Haptics:** a tick when a swipe passes the distance that rates a question, and a confirm
  on rating. Predictive back comes from targeting SDK 36+ and Navigation 3.
- **Bookmarks:** a button on each question and on each card in a question list.
- **Code blocks:** `core/code/SyntaxHighlighter.kt`, with copy and wrap controls.
- **Widgets:** `presentation/widget` has "Question of the day" and a study streak that opens
  Daily 5. Widget layouts may only use views that home screens support; `WidgetLayoutTest`
  inflates both.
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

Coverage: `./gradlew :app:koverHtmlReportDebug` (or `koverLogDebug`). Coding rules, the
90% coverage goal and what coverage leaves out are in `CLAUDE.md` and `app/build.gradle.kts`.

The content address defaults to GitHub Pages. Override it with
`-PcontentBaseUrl=https://example.com/path/`.
