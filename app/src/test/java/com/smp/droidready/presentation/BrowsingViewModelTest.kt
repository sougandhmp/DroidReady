package com.smp.droidready.presentation

import androidx.lifecycle.SavedStateHandle
import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherExtension
import com.smp.droidready.case
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.Topic
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.SearchContentUseCase
import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.presentation.home.HomeIntent
import com.smp.droidready.presentation.home.HomeViewModel
import com.smp.droidready.presentation.home.SetupStep
import com.smp.droidready.presentation.navigation.TopicKey
import com.smp.droidready.presentation.topic.TopicViewModel
import com.smp.droidready.presentation.topics.TopicsEffect
import com.smp.droidready.presentation.topics.TopicsIntent
import com.smp.droidready.presentation.topics.TopicsViewModel
import com.smp.droidready.sampleContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource

/** Home, Topics and one Topic: what they show for different content, progress and settings. */
class BrowsingViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val content = FakeContentRepository()
    private val study = FakeStudyRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()

    private fun sync() = SyncContentUseCase(content, settings, device, device)

    private fun home() = HomeViewModel(
        ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content), sync(),
        OpenTopicUseCase(study), Today { 100 },
    )

    private fun topics(savedState: SavedStateHandle = SavedStateHandle()) = TopicsViewModel(
        savedState, ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSyncStatusUseCase(content), SearchContentUseCase(), OpenTopicUseCase(study), sync(),
        SetBookmarkUseCase(study), main.dispatcher,
    )

    @ParameterizedTest(name = "{0}")
    @MethodSource("activities")
    fun anyStudyActivityEndsTheFirstRun(progress: StudyProgress) {
        study.progress.value = progress

        assertEquals(false, home().state.value.firstRun)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("setups")
    fun homeTicksTheSetupStepsAlreadyDone(case: Pair<Settings, Set<SetupStep>>) {
        val (chosen, done) = case
        settings.settings.value = chosen

        assertEquals(done, home().state.value.setup)
    }

    @ParameterizedTest(name = "last opened {0}: continue {1}, started={2}, first question {3}")
    @CsvSource(
        " , kotlin, false, k1",
        "kotlin, kotlin, true, k1",
        // Only notes, so there is no question to start with.
        "notes, notes, true, ",
        // An update removed the topic.
        "gone, kotlin, false, k1",
    )
    fun homeContinuesFromTheLastTopicIfItIsStillThere(
        last: String?, continued: String, started: Boolean, question: String?,
    ) {
        study.progress.value = StudyProgress(lastTopic = last)

        val state = home().state.value

        assertEquals(
            Triple(continued, started, question),
            Triple(state.continueTopic?.id, state.started, state.firstQuestionId),
        )
    }

    @Test
    fun homeFeaturesOnlyTheFirstSixTopicsWithQuestions() {
        val ids = (1..8).map { "t$it" }
        content.content.value = StudyContent(
            topics = (listOf("empty") + ids).mapIndexed { i, id -> Topic(id, i, id, "") },
            questions = ids.map { Question("q$it", it, "?", "A.", Level.Easy) },
        )

        assertEquals(ids.take(6), home().state.value.featuredTopics.map { it.id })
    }

    /** A tap can arrive after an update removed what was tapped, or before there is anything. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("staleTaps")
    fun aTapOnSomethingThatIsNotThereDoesNothing(tap: BrowsingViewModelTest.() -> Unit) {
        tap()

        assertEquals(null, study.progress.value.lastTopic)
    }

    /** Before the content is read, a restored track can't yet be judged, so it is kept. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("restoredTracks")
    fun aRestoredTrackIsKeptOnlyWhileTheContentHasIt(case: Pair<StudyContent, String?>) {
        val (shown, track) = case
        content.content.value = shown

        val state = topics(SavedStateHandle(mapOf("track" to "senior"))).state.value

        assertEquals(track, state.track)
    }

    @Test
    fun searchResultsFollowTheChosenTrackAndANoteOpensAtItsBlock() = runTest {
        content.content.value = withTracks
        val viewModel = topics()
        viewModel.onIntent(TopicsIntent.QueryChanged("alpha"))
        assertEquals(listOf("k3", "k1"), viewModel.state.value.matchingQuestions.map { it.id })

        viewModel.onIntent(TopicsIntent.TrackSelected("senior"))
        assertEquals(emptyList<String>(), viewModel.state.value.matchingQuestions.map { it.id })

        viewModel.onIntent(TopicsIntent.QueryChanged("non-null"))
        val note = viewModel.state.value.results.notes.single()
        viewModel.onIntent(TopicsIntent.NoteClicked(note))
        assertEquals(TopicsEffect.OpenNotes("kotlin", 1), viewModel.effects.first())
    }

    @ParameterizedTest(name = "topic {0} has levels={1}, tracks={2}")
    @CsvSource("kotlin, true, junior senior", "notes, false, ''")
    fun aTopicOffersFiltersOnlyForWhatItsQuestionsHave(
        id: String, hasLevels: Boolean, tracks: String,
    ) {
        content.content.value = withTracks

        val state = TopicViewModel(
            TopicKey(id), SavedStateHandle(), ObserveContentUseCase(content),
            ObserveProgressUseCase(study), ObserveSyncStatusUseCase(content), sync(),
            SetBookmarkUseCase(study),
        ).state.value

        assertEquals(hasLevels, state.hasLevels)
        assertEquals(tracks.split(' ').filter { it.isNotEmpty() }, state.tracks)
    }

    companion object {
        /** k2 is senior and the others junior. */
        private val withTracks = sampleContent.copy(
            questions = sampleContent.questions.map {
                it.copy(tracks = if (it.id == "k2") listOf("senior") else listOf("junior"))
            },
        )

        @JvmStatic
        fun activities() = listOf(
            case("opened a topic", StudyProgress(lastTopic = "kotlin")),
            case("studied on a day", StudyProgress(studyDays = setOf(1))),
            case("knows a question", StudyProgress(mastered = setOf("k1"))),
            case("is learning a question", StudyProgress(learning = setOf("k1"))),
        )

        @JvmStatic
        fun setups() = listOf(
            Settings() to emptySet<SetupStep>(),
            Settings(interviewDay = 120) to setOf(SetupStep.InterviewDate),
            Settings(targetRole = "Android developer") to setOf(SetupStep.Level),
            Settings(targetRole = "  ") to emptySet(),
            Settings(dailyReminder = true) to setOf(SetupStep.Reminder),
        )

        private fun tap(name: String, action: BrowsingViewModelTest.() -> Unit) = case(name, action)

        @JvmStatic
        fun staleTaps() = listOf(
            tap("a removed topic on Home") { home().onIntent(HomeIntent.TopicClicked("gone")) },
            tap("a removed topic in Topics") {
                topics().onIntent(TopicsIntent.TopicClicked("gone"))
            },
            tap("start before any topic arrives") {
                content.content.value = StudyContent()
                home().onIntent(HomeIntent.StartFirstQuestionClicked)
            },
            tap("start when no topic has questions") {
                content.content.value = sampleContent.copy(questions = emptyList())
                home().onIntent(HomeIntent.StartFirstQuestionClicked)
            },
        )

        @JvmStatic
        fun restoredTracks() = listOf(
            case("the content has it", withTracks to "senior"),
            case("an update removed it", sampleContent to null),
            case("content not read yet", StudyContent() to "senior"),
        )
    }
}
