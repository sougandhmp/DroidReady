package com.smp.droidready.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeNarrator
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherExtension
import com.smp.droidready.case
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.domain.repository.Narration
import com.smp.droidready.domain.usecase.GetContentVersionUseCase
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveLastSyncedUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.BuildQuizUseCase
import com.smp.droidready.domain.usecase.RecordQuizAnswerUseCase
import com.smp.droidready.domain.usecase.SaveReadingPositionUseCase
import com.smp.droidready.domain.usecase.SetChecklistItemUseCase
import com.smp.droidready.domain.usecase.SetTopicDoneUseCase
import com.smp.droidready.domain.usecase.WeakTopicsUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.RateQuestionUseCase
import com.smp.droidready.domain.usecase.SaveProfileUseCase
import com.smp.droidready.domain.usecase.SearchContentUseCase
import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import com.smp.droidready.domain.usecase.SetDailyReminderUseCase
import com.smp.droidready.domain.usecase.SetInterviewDayUseCase
import com.smp.droidready.domain.usecase.SetShowAllDetailsUseCase
import com.smp.droidready.domain.usecase.SetWifiOnlyUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.domain.usecase.UndoRatingUseCase
import com.smp.droidready.domain.usecase.UpdateSpeechUseCase
import com.smp.droidready.domain.usecase.UpdateTextSizeUseCase
import com.smp.droidready.domain.usecase.UpdateThemeUseCase
import com.smp.droidready.presentation.home.HomeEffect
import com.smp.droidready.presentation.home.HomeIntent
import com.smp.droidready.presentation.home.HomeViewModel
import com.smp.droidready.presentation.navigation.QuestionKey
import com.smp.droidready.presentation.navigation.QuizKey
import com.smp.droidready.presentation.navigation.ReaderKey
import com.smp.droidready.presentation.quiz.QuizIntent
import com.smp.droidready.presentation.quiz.QuizViewModel
import com.smp.droidready.presentation.reader.ReaderIntent
import com.smp.droidready.presentation.reader.ReaderViewModel
import com.smp.droidready.presentation.profile.ProfileDialog
import com.smp.droidready.presentation.profile.ProfileEffect
import com.smp.droidready.presentation.profile.ProfileIntent
import com.smp.droidready.presentation.profile.ProfileViewModel
import com.smp.droidready.presentation.question.QuestionEffect
import com.smp.droidready.presentation.question.QuestionIntent
import com.smp.droidready.presentation.question.QuestionViewModel
import com.smp.droidready.presentation.topics.TopicsEffect
import com.smp.droidready.presentation.topics.TopicsIntent
import com.smp.droidready.presentation.topics.TopicsViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource

/** What each screen's actions do, one table for each kind of result. */
class ScreenActionTableTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val content = FakeContentRepository()
    private val study = FakeStudyRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()
    private val narrator = FakeNarrator()
    private val today = Today { 100 }

    private fun sync() = SyncContentUseCase(content, settings, device, device)

    private fun home() = HomeViewModel(
        ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content), sync(),
        OpenTopicUseCase(study), today,
    )

    private fun topics() = TopicsViewModel(
        SavedStateHandle(), ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSyncStatusUseCase(content), SearchContentUseCase(), OpenTopicUseCase(study), sync(),
        SetBookmarkUseCase(study), main.dispatcher,
    )

    private fun question() = QuestionViewModel(
        QuestionKey("k1", visit = 0), SavedStateHandle(), ObserveContentUseCase(content),
        ObserveProgressUseCase(study), ObserveSettingsUseCase(settings),
        ObserveSyncStatusUseCase(content), RateQuestionUseCase(study, today, device),
        UndoRatingUseCase(study), SetBookmarkUseCase(study), sync(),
    )

    private fun profile() = ProfileViewModel(
        SavedStateHandle(), ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
        ObserveLastSyncedUseCase(content), GetContentVersionUseCase(content),
        SaveProfileUseCase(settings), SetInterviewDayUseCase(settings),
        SetDailyReminderUseCase(settings, device), UpdateThemeUseCase(settings),
        SetWifiOnlyUseCase(settings, device), SetShowAllDetailsUseCase(settings),
        UpdateTextSizeUseCase(settings), sync(), UpdateSpeechUseCase(settings), narrator, today,
    )

    private fun quiz() = QuizViewModel(
        QuizKey(), SavedStateHandle(), ObserveContentUseCase(content),
        ObserveSyncStatusUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), WeakTopicsUseCase(), BuildQuizUseCase(),
        RecordQuizAnswerUseCase(study, today, device), sync(), today,
    )

    private fun reader() = ReaderViewModel(
        ReaderKey("kotlin"), ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
        SetChecklistItemUseCase(study), SetTopicDoneUseCase(study),
        UpdateTextSizeUseCase(settings), OpenTopicUseCase(study),
        SaveReadingPositionUseCase(study), UpdateSpeechUseCase(settings), sync(), narrator,
        main.dispatcher,
    )

    /** A screen that can speak must give up the phone's voice when it goes for good. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("speakingScreens")
    fun leavingAScreenReleasesTheVoice(screen: ScreenActionTableTest.() -> ViewModel) {
        val store = ViewModelStore()
        store.put("screen", screen())
        assertFalse(narrator.released)

        store.clear()

        assertTrue(narrator.released)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("homeEffects")
    fun aHomeActionAsksForTheRightScreen(case: Pair<HomeIntent, HomeEffect>) = runTest {
        val (intent, effect) = case
        val viewModel = home()
        viewModel.onIntent(intent)
        assertEquals(effect, viewModel.effects.first())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("topicsEffects")
    fun aTopicsActionAsksForTheRightScreen(case: Pair<TopicsIntent, TopicsEffect>) = runTest {
        val (intent, effect) = case
        val viewModel = topics()
        viewModel.onIntent(intent)
        assertEquals(effect, viewModel.effects.first())
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("retries")
    fun everyRetryChecksForContentAgain(retry: ScreenActionTableTest.() -> Unit) {
        retry()
        assertEquals(1, content.syncCount)
    }

    class SettingCase(val intent: ProfileIntent, val expected: Settings)

    @ParameterizedTest(name = "{0}")
    @MethodSource("profileSettings")
    fun aProfileSwitchIsSaved(case: SettingCase) {
        val viewModel = profile()
        viewModel.onIntent(case.intent)
        assertEquals(case.expected, settings.settings.value)
    }

    @ParameterizedTest
    @EnumSource(ProfileDialog::class)
    fun aDialogOpensAndCloses(dialog: ProfileDialog) {
        val viewModel = profile()
        viewModel.onIntent(ProfileIntent.DialogRequested(dialog))
        assertEquals(dialog, viewModel.state.value.dialog)
        viewModel.onIntent(ProfileIntent.DialogDismissed)
        assertNull(viewModel.state.value.dialog)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sampleEnds")
    fun aPlayingSampleCanBeStopped(stop: ProfileIntent) {
        val viewModel = profile()
        viewModel.onIntent(ProfileIntent.SampleClicked("Sample."))
        assertTrue(viewModel.state.value.samplePlaying)

        viewModel.onIntent(stop)

        assertFalse(viewModel.state.value.samplePlaying)
    }

    @Test
    fun profileAsksForFeedbackAndReportsAPhoneThatCannotSpeak() = runTest {
        val viewModel = profile()
        viewModel.onIntent(ProfileIntent.FeedbackClicked)
        assertEquals(ProfileEffect.OpenFeedback, viewModel.effects.first())

        narrator.narration.value = Narration.Unavailable
        assertEquals(ProfileEffect.ReadAloudUnavailable, viewModel.effects.first())
    }

    @Test
    fun aQuestionCanBeClosedAndItsReportAndUndoDismissed() = runTest {
        val viewModel = question()
        viewModel.onIntent(QuestionIntent.ReportProblem)
        viewModel.onIntent(QuestionIntent.ReportDismissed)
        assertFalse(viewModel.state.value.reporting)

        viewModel.onIntent(QuestionIntent.Rate(true))
        viewModel.onIntent(QuestionIntent.UndoExpired)
        assertNull(viewModel.state.value.undo)

        viewModel.onIntent(QuestionIntent.BackClicked)
        assertEquals(QuestionEffect.Close, viewModel.effects.first())
    }

    companion object {
        @JvmStatic
        fun homeEffects() = listOf(
            HomeIntent.TopicClicked("kotlin") to HomeEffect.OpenTopic("kotlin"),
            HomeIntent.TopicClicked("notes") to HomeEffect.OpenNotes("notes"),
            HomeIntent.StartFirstQuestionClicked to HomeEffect.OpenQuestion("k1"),
            HomeIntent.SetupClicked to HomeEffect.OpenProfile,
            HomeIntent.DailyQuizClicked to HomeEffect.OpenDailyQuiz,
            HomeIntent.SeeAllClicked to HomeEffect.OpenTopics,
        )

        @JvmStatic
        fun topicsEffects() = listOf(
            TopicsIntent.TopicClicked("kotlin") to TopicsEffect.OpenTopic("kotlin", null),
            TopicsIntent.TopicClicked("notes") to TopicsEffect.OpenNotes("notes", 0),
            TopicsIntent.QuestionClicked("k2") to TopicsEffect.OpenQuestion("k2"),
        )

        private fun retry(name: String, action: ScreenActionTableTest.() -> Unit) = case(name, action)

        @JvmStatic
        fun retries() = listOf(
            retry("home") { home().onIntent(HomeIntent.Refresh) },
            retry("topics") { topics().onIntent(TopicsIntent.Retry) },
            retry("question") { question().onIntent(QuestionIntent.Retry) },
            retry("profile") { profile().onIntent(ProfileIntent.CheckForUpdates) },
            retry("quiz") { quiz().onIntent(QuizIntent.Retry) },
            retry("reader") { reader().onIntent(ReaderIntent.Retry) },
        )

        private fun screen(name: String, create: ScreenActionTableTest.() -> ViewModel) =
            case(name, create)

        @JvmStatic
        fun speakingScreens() = listOf(
            screen("reader") { reader() },
            screen("profile") { profile() },
        )

        private fun setting(name: String, intent: ProfileIntent, expected: Settings) =
            case(name, SettingCase(intent, expected))

        @JvmStatic
        fun profileSettings() = listOf(
            setting("reminder", ProfileIntent.ReminderChanged(true), Settings(dailyReminder = true)),
            setting("Wi-Fi only", ProfileIntent.WifiOnlyChanged(true), Settings(wifiOnly = true)),
            setting(
                "show all details", ProfileIntent.ShowAllDetailsChanged(true),
                Settings(showAllDetails = true),
            ),
            setting(
                "text size", ProfileIntent.TextSizeChanged(TextSize.Large),
                Settings(textSize = TextSize.Large),
            ),
            setting(
                "theme", ProfileIntent.ThemeModeChanged(ThemeMode.Dark),
                Settings(themeMode = ThemeMode.Dark),
            ),
            setting("interview date", ProfileIntent.InterviewDayChosen(120), Settings(interviewDay = 120)),
        )

        @JvmStatic
        fun sampleEnds() = listOf(ProfileIntent.StopSample, ProfileIntent.SampleClicked("Sample."))
    }
}
