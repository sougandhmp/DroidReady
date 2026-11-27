package com.smp.droidready.presentation

import com.smp.droidready.domain.usecase.UpdateSpeechUseCase
import com.smp.droidready.FakeNarrator
import com.smp.droidready.presentation.topic.TopicViewModel
import com.smp.droidready.presentation.topic.TopicIntent
import com.smp.droidready.presentation.saved.SavedIntent
import com.smp.droidready.presentation.navigation.TopicKey
import com.smp.droidready.presentation.navigation.QuestionKey
import com.smp.droidready.presentation.navigation.QuizKey
import com.smp.droidready.sampleContent
import java.net.URLDecoder
import com.smp.droidready.presentation.saved.SavedViewModel
import com.smp.droidready.presentation.question.Detail
import com.smp.droidready.presentation.home.SetupStep
import com.smp.droidready.presentation.ReportReason
import com.smp.droidready.domain.usecase.UpdateTextSizeUseCase
import com.smp.droidready.domain.usecase.SetShowAllDetailsUseCase
import com.smp.droidready.domain.model.QuizKind
import androidx.lifecycle.SavedStateHandle
import com.smp.droidready.FakeDevice
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.domain.model.Topic
import com.smp.droidready.domain.usecase.GetContentVersionUseCase
import com.smp.droidready.domain.usecase.ObserveLastSyncedUseCase
import com.smp.droidready.domain.usecase.SaveProfileUseCase
import com.smp.droidready.domain.usecase.SetDailyReminderUseCase
import com.smp.droidready.domain.usecase.SetInterviewDayUseCase
import com.smp.droidready.domain.usecase.SetWifiOnlyUseCase
import com.smp.droidready.domain.usecase.WeakTopicsUseCase
import com.smp.droidready.presentation.profile.ProfileDialog
import com.smp.droidready.presentation.topics.TopicsEffect
import com.smp.droidready.presentation.topics.TopicsIntent
import com.smp.droidready.presentation.topics.TopicsViewModel
import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherRule
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.usecase.BuildQuizUseCase
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.RateQuestionUseCase
import com.smp.droidready.domain.usecase.RecordQuizAnswerUseCase
import com.smp.droidready.domain.usecase.SearchContentUseCase
import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.UndoRatingUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.domain.usecase.UpdateThemeUseCase
import com.smp.droidready.presentation.home.HomeEffect
import com.smp.droidready.presentation.home.HomeIntent
import com.smp.droidready.presentation.home.HomeViewModel
import com.smp.droidready.presentation.profile.ProfileIntent
import com.smp.droidready.presentation.profile.ProfileViewModel
import com.smp.droidready.presentation.question.QuestionEffect
import com.smp.droidready.presentation.question.QuestionIntent
import com.smp.droidready.presentation.question.QuestionViewModel
import com.smp.droidready.presentation.quiz.QuizIntent
import com.smp.droidready.presentation.quiz.QuizViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val content = FakeContentRepository()
    private val study = FakeStudyRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()
    private val today = Today { 100 }

    private fun syncUseCase() = SyncContentUseCase(content, settings, device, device)

    private fun question(
        savedState: SavedStateHandle = SavedStateHandle(),
        key: QuestionKey = QuestionKey("k1", visit = 0),
    ) = QuestionViewModel(
        key, savedState, ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
        RateQuestionUseCase(study, today, device), UndoRatingUseCase(study),
        SetBookmarkUseCase(study), syncUseCase(),
    )

    private fun quiz(savedState: SavedStateHandle, key: QuizKey = QuizKey()) = QuizViewModel(
        key, savedState, ObserveContentUseCase(content), ObserveSyncStatusUseCase(content),
        ObserveProgressUseCase(study), ObserveSettingsUseCase(settings), WeakTopicsUseCase(),
        BuildQuizUseCase(), RecordQuizAnswerUseCase(study, today, device), syncUseCase(), today,
    )

    @Test
    fun detailsStartClosedUnlessTheSettingOpensEverything() = runTest {
        content.content.value = sampleContent.copy(
            questions = sampleContent.questions.map {
                it.copy(whyAsked = "Why.", commonMistake = "Slip.", followUp = "Next?")
            }
        )
        val viewModel = question()
        assertEquals(emptySet<Detail>(), viewModel.state.value.openDetails)
        assertFalse(viewModel.state.value.allOpen)

        viewModel.onIntent(QuestionIntent.ToggleAllDetails)
        assertTrue(viewModel.state.value.allOpen)
        viewModel.onIntent(QuestionIntent.ToggleAllDetails)
        assertEquals(emptySet<Detail>(), viewModel.state.value.openDetails)

        settings.setShowAllDetails(true)
        val everything = question()
        assertTrue(everything.state.value.allOpen)
    }

    @Test
    fun openSectionsAreRestoredAndResetForTheNextQuestion() = runTest {
        val saved = SavedStateHandle()
        val viewModel = question(saved)
        viewModel.onIntent(QuestionIntent.ToggleDetail(Detail.About))
        assertEquals(viewModel.state.value.openDetails, question(saved).state.value.openDetails)

        viewModel.onIntent(QuestionIntent.Rate(true))
        assertEquals(emptySet<Detail>(), viewModel.state.value.openDetails)
    }

    @Test
    fun undoRestoresTheOldRatingAndGoesBack() = runTest {
        study.progress.value = study.progress.value.copy(learning = setOf("k1"))
        val viewModel = question()
        viewModel.onIntent(QuestionIntent.Reveal)
        viewModel.onIntent(QuestionIntent.Rate(true))
        assertEquals("k2", viewModel.state.value.question?.id)
        assertEquals("k1", viewModel.state.value.undo?.questionId)

        viewModel.onIntent(QuestionIntent.UndoRating)
        assertEquals("k1", viewModel.state.value.question?.id)
        assertTrue(viewModel.state.value.revealed)
        assertNull(viewModel.state.value.undo)
        assertEquals(setOf("k1"), study.progress.value.learning)
        assertEquals(emptySet<String>(), study.progress.value.mastered)
    }

    @Test
    fun reportingAsksFirstThenOpensTheIssueWithTheReason() = runTest {
        val viewModel = question()
        viewModel.onIntent(QuestionIntent.ReportProblem)
        assertTrue(viewModel.state.value.reporting)

        viewModel.onIntent(QuestionIntent.ReportSubmitted(ReportReason.Outdated, "Since 17."))
        assertFalse(viewModel.state.value.reporting)
        val url = (viewModel.effects.first() as QuestionEffect.OpenLink).url
        val body = URLDecoder.decode(url.substringAfter("&body="), "UTF-8")
        assertTrue("It's outdated" in body && "Since 17." in body && "k1" in body)
    }

    @Test
    fun aBugQuestionIsAnsweredByTappingALine() = runTest {
        content.content.value = sampleContent.copy(
            quiz = listOf(
                QuizQuestion(
                    "bug", "kotlin", "Bug?", "a\nb\nc", listOf("x", "y"), 0, "Because.",
                    kind = QuizKind.Bug, bugLines = listOf(2),
                )
            )
        )
        val saved = SavedStateHandle()
        val viewModel = quiz(saved)
        viewModel.onIntent(QuizIntent.CheckLine)
        viewModel.onIntent(QuizIntent.Pick(0))
        assertNull(viewModel.state.value.picked)

        viewModel.onIntent(QuizIntent.SelectLine(9))
        assertNull(viewModel.state.value.line)
        viewModel.onIntent(QuizIntent.SelectLine(3))
        viewModel.onIntent(QuizIntent.SelectLine(2))
        assertEquals(2, quiz(saved).state.value.line)

        viewModel.onIntent(QuizIntent.CheckLine)
        assertTrue(viewModel.state.value.isCorrect)
        assertEquals(1, viewModel.state.value.score)
        viewModel.onIntent(QuizIntent.SelectLine(1))
        assertEquals(2, viewModel.state.value.line)
        assertEquals(listOf("bug" to true), study.quizAnswers)
    }

    @Test
    fun savedIsEmptyOnlyBeforeAnythingIsSavedOrStudied() = runTest {
        fun saved() = SavedViewModel(
            SavedStateHandle(), ObserveContentUseCase(content), ObserveProgressUseCase(study), today,
            SetBookmarkUseCase(study),
        )
        assertTrue(saved().state.value.nothingYet)
        study.setBookmarked("k1", true)
        assertFalse(saved().state.value.nothingYet)
    }

    @Test
    fun questionsCanBeBookmarkedFromTheLists() {
        val saved = SavedViewModel(
            SavedStateHandle(), ObserveContentUseCase(content), ObserveProgressUseCase(study), today,
            SetBookmarkUseCase(study),
        )
        val topics = TopicsViewModel(
            SavedStateHandle(), ObserveContentUseCase(content), ObserveProgressUseCase(study),
            ObserveSyncStatusUseCase(content), SearchContentUseCase(), OpenTopicUseCase(study),
            syncUseCase(), SetBookmarkUseCase(study), main.dispatcher,
        )
        val topic = TopicViewModel(
            TopicKey("kotlin"), SavedStateHandle(), ObserveContentUseCase(content),
            ObserveProgressUseCase(study), ObserveSyncStatusUseCase(content), syncUseCase(),
            SetBookmarkUseCase(study),
        )

        topic.onIntent(TopicIntent.BookmarkChanged("k2", true))
        assertEquals(setOf("k2"), topic.state.value.bookmarks)
        assertEquals(setOf("k2"), topics.state.value.bookmarks)
        assertEquals(listOf("k2"), saved.state.value.bookmarked.map { it.id })

        topics.onIntent(TopicsIntent.BookmarkChanged("k1", true))
        saved.onIntent(SavedIntent.BookmarkChanged("k2", false))
        assertEquals(setOf("k1"), topic.state.value.bookmarks)
    }

    @Test
    fun firstRunStartsAtTheFirstQuestionAndTicksDoneSteps() = runTest {
        settings.setTargetRole("Senior")
        val home = HomeViewModel(
            ObserveContentUseCase(content), ObserveProgressUseCase(study),
            ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
            syncUseCase(), OpenTopicUseCase(study), today,
        )
        assertTrue(home.state.value.firstRun)
        assertEquals(setOf(SetupStep.Level), home.state.value.setup)

        home.onIntent(HomeIntent.StartFirstQuestionClicked)
        assertEquals(HomeEffect.OpenQuestion("k1"), home.effects.first())
        assertFalse(home.state.value.firstRun)
    }

    private fun QuizViewModel.deckIds() = state.value.deck.map { it.id }.sorted()

    @Test
    fun quizTrackNarrowsTheDeckAndIsRestored() = runTest {
        val saved = SavedStateHandle()
        val viewModel = quiz(saved)
        assertEquals(listOf("junior", "senior"), viewModel.state.value.tracks)
        assertTrue(viewModel.state.value.canFilter)

        viewModel.onIntent(QuizIntent.TrackChanged("senior"))
        assertEquals(listOf("quiz2", "quiz3"), viewModel.deckIds())

        // After process death the same questions come back in the same order.
        val restored = quiz(saved)
        assertEquals("senior", restored.state.value.track)
        assertEquals(viewModel.state.value.deck, restored.state.value.deck)

        viewModel.onIntent(QuizIntent.TrackChanged(null))
        assertEquals(3, viewModel.state.value.deck.size)
    }

    @Test
    fun quizTrackIsLockedAfterTheFirstAnswerAndKeptForAnotherRound() = runTest {
        val viewModel = quiz(SavedStateHandle(), QuizKey(track = "senior"))
        assertEquals(listOf("quiz2", "quiz3"), viewModel.deckIds())

        viewModel.onIntent(QuizIntent.Pick(0))
        assertFalse(viewModel.state.value.canFilter)
        viewModel.onIntent(QuizIntent.TrackChanged("junior"))
        assertEquals("senior", viewModel.state.value.track)
        assertEquals(listOf("quiz2", "quiz3"), viewModel.deckIds())

        viewModel.onIntent(QuizIntent.PracticeAgain)
        assertEquals(listOf("quiz2", "quiz3"), viewModel.deckIds())
    }

    @Test
    fun quizFallsBackToEveryTrackWhenTheRequestedOneHasNoQuestions() = runTest {
        val viewModel = quiz(SavedStateHandle(), QuizKey("kotlin", "system-design"))
        assertNull(viewModel.state.value.track)
        assertEquals(3, viewModel.state.value.deck.size)

        viewModel.onIntent(QuizIntent.TrackChanged("unknown"))
        assertNull(viewModel.state.value.track)
    }

    @Test
    fun ratingMovesThroughTheFilteredQuestionsThenCloses() = runTest {
        val viewModel = question(key = QuestionKey("k1", level = Level.Easy))
        assertEquals(1 to 2, viewModel.state.value.position to viewModel.state.value.total)

        viewModel.onIntent(QuestionIntent.Reveal)
        viewModel.onIntent(QuestionIntent.Rate(true))
        assertEquals("k3", viewModel.state.value.question?.id)
        assertFalse(viewModel.state.value.revealed)

        viewModel.onIntent(QuestionIntent.Rate(false))
        assertEquals(QuestionEffect.Close, viewModel.effects.first())
        assertEquals(setOf("k1"), study.progress.value.mastered)
        assertEquals(setOf("k3"), study.progress.value.learning)
    }

    @Test
    fun bookmarkStateComesBackFromTheRepository() {
        val viewModel = question(key = QuestionKey("k2"))
        viewModel.onIntent(QuestionIntent.ToggleBookmark)
        assertTrue(viewModel.state.value.bookmarked)
        viewModel.onIntent(QuestionIntent.ToggleBookmark)
        assertFalse(viewModel.state.value.bookmarked)
    }

    @Test
    fun quizScoresOnlyTheFirstPick() {
        val viewModel = quiz(SavedStateHandle())
        val right = viewModel.state.value.question!!.answer
        viewModel.onIntent(QuizIntent.Pick(right))
        viewModel.onIntent(QuizIntent.Pick(1 - right))
        assertEquals(right, viewModel.state.value.picked)
        assertEquals(1, viewModel.state.value.score)
        assertEquals(1, study.quizAnswers.size)
    }

    @Test
    fun aSyncDuringAQuizKeepsItsQuestions() {
        val viewModel = quiz(SavedStateHandle())
        val deck = viewModel.state.value.deck
        content.content.value = content.content.value.copy(quiz = emptyList())
        assertEquals(deck, viewModel.state.value.deck)
    }

    @Test
    fun quizPositionSurvivesProcessDeath() {
        val saved = SavedStateHandle()
        val first = quiz(saved)
        first.onIntent(QuizIntent.Pick(first.state.value.question!!.answer))
        first.onIntent(QuizIntent.Next)

        val restored = quiz(saved).state.value
        assertEquals(1, restored.index)
        assertEquals(1, restored.score)
        assertNull(restored.picked)
        assertEquals(first.state.value.deck, restored.deck)
    }

    @Test
    fun homeOpensNotesForTopicsWithoutQuestions() = runTest {
        val viewModel = HomeViewModel(
            ObserveContentUseCase(content), ObserveProgressUseCase(study),
            ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
            syncUseCase(), OpenTopicUseCase(study), today,
        )
        assertEquals(listOf("kotlin"), viewModel.state.value.featuredTopics.map { it.id })
        viewModel.onIntent(HomeIntent.TopicClicked("notes"))
        assertEquals(HomeEffect.OpenNotes("notes"), viewModel.effects.first())
        assertEquals("notes", viewModel.state.value.continueTopic?.id)
    }

    private fun profile(savedState: SavedStateHandle = SavedStateHandle()) = ProfileViewModel(
        savedState, ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
        ObserveLastSyncedUseCase(content), GetContentVersionUseCase(content),
        SaveProfileUseCase(settings), SetInterviewDayUseCase(settings),
        SetDailyReminderUseCase(settings, device), UpdateThemeUseCase(settings),
        SetWifiOnlyUseCase(settings, device), SetShowAllDetailsUseCase(settings),
        UpdateTextSizeUseCase(settings), syncUseCase(), UpdateSpeechUseCase(settings),
        FakeNarrator(), today,
    )

    @Test
    fun savingTheProfileTrimsAndClosesTheDialog() {
        val viewModel = profile()
        viewModel.onIntent(ProfileIntent.DialogRequested(ProfileDialog.EditProfile))
        viewModel.onIntent(ProfileIntent.ProfileSaved(" Sam ", " Android developer "))
        assertNull(viewModel.state.value.dialog)
        assertEquals("Sam", viewModel.state.value.name)
        assertEquals("Android developer", viewModel.state.value.targetRole)
    }

    @Test
    fun anOpenDialogSurvivesProcessDeath() {
        val saved = SavedStateHandle()
        profile(saved).onIntent(ProfileIntent.DialogRequested(ProfileDialog.InterviewDate))
        assertEquals(ProfileDialog.InterviewDate, profile(saved).state.value.dialog)
    }

    @Test
    fun interviewCountdownAndSwitches() {
        val viewModel = profile()
        viewModel.onIntent(ProfileIntent.InterviewDayChosen(109))
        assertEquals(9L, viewModel.state.value.daysToInterview)

        viewModel.onIntent(ProfileIntent.ReminderChanged(true))
        assertTrue(device.reminderOn)
        viewModel.onIntent(ProfileIntent.ReminderChanged(false))
        assertFalse(device.reminderOn)

        viewModel.onIntent(ProfileIntent.WifiOnlyChanged(true))
        assertEquals(true, device.syncOnWifiOnly)

        viewModel.onIntent(ProfileIntent.ThemeModeChanged(ThemeMode.Dark))
        assertEquals(ThemeMode.Dark, viewModel.state.value.themeMode)
        viewModel.onIntent(ProfileIntent.ThemeModeChanged(ThemeMode.Light))
        assertEquals(ThemeMode.Light, viewModel.state.value.themeMode)
        // "System" can be chosen again, which the old switch couldn't do.
        viewModel.onIntent(ProfileIntent.ThemeModeChanged(ThemeMode.System))
        assertEquals(ThemeMode.System, settings.settings.value.themeMode)
    }

    @Test
    fun dailyFiveStartsWithWeakTopicsOnlyWhenAnInterviewIsAhead() {
        // Six topics, one quiz question each. Daily 5 can only fit five of them.
        val ids = (1..6).map { "t$it" }
        content.content.value = StudyContent(
            topics = ids.mapIndexed { i, id -> Topic(id, i, id, "") },
            questions = ids.map { Question("q-$it", it, "?", "a", null) },
            quiz = ids.map { QuizQuestion("z-$it", it, "?", null, listOf("a", "b"), 0, "e") },
        )
        study.progress.value = StudyProgress(learning = setOf("q-t4"))
        fun firstTopic() = quiz(SavedStateHandle()).state.value.deck.first().topicId

        val unfocused = firstTopic()
        settings.settings.value = Settings(interviewDay = 99) // yesterday
        assertEquals(unfocused, firstTopic())
        settings.settings.value = Settings(interviewDay = 100) // today
        assertEquals("t4", firstTopic())
    }

    @Test
    fun topicsSearchListsQuestionMatchesBeforeAnswerMatches() {
        val viewModel = TopicsViewModel(
            SavedStateHandle(), ObserveContentUseCase(content), ObserveProgressUseCase(study),
            ObserveSyncStatusUseCase(content), SearchContentUseCase(), OpenTopicUseCase(study),
            syncUseCase(), SetBookmarkUseCase(study), main.dispatcher,
        )
        assertEquals(listOf("kotlin", "notes"), viewModel.state.value.topics.map { it.id })
        assertFalse(viewModel.state.value.searching)
        viewModel.onIntent(TopicsIntent.QueryChanged("ALPHA"))
        assertTrue(viewModel.state.value.searching)
        assertEquals(listOf("k3", "k1"), viewModel.state.value.results.questions.map { it.id })
        viewModel.onIntent(TopicsIntent.QueryChanged("non-null"))
        val note = viewModel.state.value.results.notes.single()
        assertEquals("Null safety", note.heading)
        assertEquals(1, note.blockIndex)
    }

    @Test
    fun aTrackFiltersTopicsAndTheQuestionsSteppedThrough() = runTest {
        content.content.value = content.content.value.let { sample ->
            sample.copy(
                questions = sample.questions.map {
                    it.copy(tracks = if (it.id == "k2") listOf("senior") else listOf("junior"))
                },
            )
        }
        val topics = TopicsViewModel(
            SavedStateHandle(), ObserveContentUseCase(content), ObserveProgressUseCase(study),
            ObserveSyncStatusUseCase(content), SearchContentUseCase(), OpenTopicUseCase(study),
            syncUseCase(), SetBookmarkUseCase(study), main.dispatcher,
        )
        assertEquals(listOf("junior", "senior"), topics.state.value.tracks)
        topics.onIntent(TopicsIntent.TrackSelected("senior"))
        assertEquals(listOf("kotlin" to 1), topics.state.value.topics.map { it.id to it.questionCount })
        topics.onIntent(TopicsIntent.TopicClicked("kotlin"))
        assertEquals(TopicsEffect.OpenTopic("kotlin", "senior"), topics.effects.first())

        val stepping = question(key = QuestionKey("k1", track = "junior"))
        assertEquals(1 to 2, stepping.state.value.position to stepping.state.value.total)
        stepping.onIntent(QuestionIntent.Rate(true))
        assertEquals("k3", stepping.state.value.question?.id)
    }

    @Test
    fun homeShowsTheFirstRunCardOnlyBeforeAnyActivity() {
        val home = HomeViewModel(
            ObserveContentUseCase(content), ObserveProgressUseCase(study),
            ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
            syncUseCase(), OpenTopicUseCase(study), today,
        )
        assertTrue(home.state.value.firstRun)
        home.onIntent(HomeIntent.TopicClicked("kotlin"))
        assertFalse(home.state.value.firstRun)
    }

    @Test
    fun quizResultsListEachAnswerAndTheMissedTopics() {
        content.content.value = content.content.value.let { sample ->
            sample.copy(
                topics = sample.topics + Topic("compose", 3, "Compose", ""),
                quiz = sample.quiz + QuizQuestion("quizC", "compose", "QC", null, listOf("right", "wrong"), 0, "Why."),
            )
        }
        val saved = SavedStateHandle()
        val viewModel = quiz(saved)
        val deck = viewModel.state.value.deck
        // Wrong on every Kotlin question, right on Compose.
        deck.forEach { question ->
            // The options are shuffled, so the right one isn't always first.
            val right = question.answer
            viewModel.onIntent(QuizIntent.Pick(if (question.topicId == "compose") right else 1 - right))
            viewModel.onIntent(QuizIntent.Next)
        }
        with(viewModel.state.value) {
            assertTrue(finished)
            assertEquals(deck.map { it.topicId == "compose" }, answers)
            assertEquals(listOf("kotlin"), missedTopics)
        }
        // The list comes back after process death, so the results don't change.
        assertEquals(viewModel.state.value.answers, quiz(saved).state.value.answers)

        viewModel.onIntent(QuizIntent.PracticeAgain)
        assertTrue(viewModel.state.value.answers.isEmpty())
        assertTrue(viewModel.state.value.missedTopics.isEmpty())
    }

    @Test
    fun aQuizAnswerIsRecordedOncePerQuestion() {
        val viewModel = quiz(SavedStateHandle())
        viewModel.onIntent(QuizIntent.Pick(0))
        viewModel.onIntent(QuizIntent.Pick(1))
        assertEquals(listOf(true), viewModel.state.value.answers)
    }

    @Test
    fun topicMarksStillLearningQuestions() = runTest {
        study.rateQuestion("k2", mastered = false, today = 1)
        val topic = TopicViewModel(
            TopicKey("kotlin"), SavedStateHandle(), ObserveContentUseCase(content),
            ObserveProgressUseCase(study), ObserveSyncStatusUseCase(content), syncUseCase(),
            SetBookmarkUseCase(study),
        )
        assertEquals(setOf("k2"), topic.state.value.learning)
        study.rateQuestion("k2", mastered = true, today = 1)
        assertTrue(topic.state.value.learning.isEmpty())
    }

    @Test
    fun homeCountsQuestionsToReviewThatAreStillInTheContent() = runTest {
        val home = HomeViewModel(
            ObserveContentUseCase(content), ObserveProgressUseCase(study),
            ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
            syncUseCase(), OpenTopicUseCase(study), today,
        )
        assertEquals(0, home.state.value.toReview)
        study.rateQuestion("k1", mastered = false, today = 1)
        study.rateQuestion("k2", mastered = false, today = 1)
        // A question an update removed isn't counted.
        study.rateQuestion("gone", mastered = false, today = 1)
        assertEquals(2, home.state.value.toReview)
        study.rateQuestion("k1", mastered = true, today = 1)
        assertEquals(1, home.state.value.toReview)
    }

}
