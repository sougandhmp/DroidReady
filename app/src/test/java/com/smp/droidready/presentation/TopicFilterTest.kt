package com.smp.droidready.presentation

import androidx.lifecycle.SavedStateHandle
import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherExtension
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.RateQuestionUseCase
import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.domain.usecase.UndoRatingUseCase
import com.smp.droidready.presentation.navigation.QuestionKey
import com.smp.droidready.presentation.navigation.TopicKey
import com.smp.droidready.presentation.question.QuestionViewModel
import com.smp.droidready.presentation.topic.TopicEffect
import com.smp.droidready.presentation.topic.TopicIntent
import com.smp.droidready.presentation.topic.TopicViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Named
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource

/** The Topic screen's filter sheet: a track, any number of levels, and counts for each. */
class TopicFilterTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    // In the sample: k1 Easy, k2 Hard, k3 Easy. Here k2 is senior and the others junior.
    private val content = FakeContentRepository().apply {
        content.value = content.value.let { sample ->
            sample.copy(
                questions = sample.questions.map {
                    it.copy(tracks = if (it.id == "k2") listOf("senior") else listOf("junior"))
                },
            )
        }
    }
    private val study = FakeStudyRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()

    private fun topic(savedState: SavedStateHandle = SavedStateHandle()) = TopicViewModel(
        TopicKey("kotlin"), savedState, ObserveContentUseCase(content),
        ObserveProgressUseCase(study), ObserveSyncStatusUseCase(content),
        SyncContentUseCase(content, settings, device, device), SetBookmarkUseCase(study),
    )

    private fun question(key: QuestionKey) = QuestionViewModel(
        key, SavedStateHandle(), ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
        RateQuestionUseCase(study, Today { 100 }, device), UndoRatingUseCase(study),
        SetBookmarkUseCase(study), SyncContentUseCase(content, settings, device, device),
    )

    @ParameterizedTest(name = "{0}")
    @MethodSource("levelChoices")
    fun levelsCanBeCombinedAndAreRestored(levels: Set<Level>, shown: List<String>) {
        val savedState = SavedStateHandle()
        val viewModel = topic(savedState)
        levels.forEach { viewModel.onIntent(TopicIntent.LevelToggled(it)) }

        val restored = topic(savedState).state.value

        assertEquals(levels, restored.levels)
        assertEquals(shown, restored.shownQuestions.map { it.id })
        assertEquals(levels.size, restored.activeFilters)
    }

    @ParameterizedTest(name = "track {0} with Easy shows {1}")
    @CsvSource(", 2", "junior, 2", "senior, 0")
    fun eachTrackSaysHowManyItWouldShowWithTheLevelsKept(track: String?, count: Int) {
        val viewModel = topic()
        viewModel.onIntent(TopicIntent.LevelToggled(Level.Easy))
        assertEquals(count, viewModel.state.value.countForTrack(track))
    }

    @ParameterizedTest(name = "{0} on track {1}: {2}")
    @CsvSource("Easy, , 2", "Hard, , 1", "Medium, , 0", "Easy, senior, 0", "Hard, senior, 1")
    fun eachLevelSaysHowManyTheTrackHas(level: Level, track: String?, count: Int) {
        val viewModel = topic()
        viewModel.onIntent(TopicIntent.TrackChanged(track))
        assertEquals(count, viewModel.state.value.countForLevel(level))
    }

    @Test
    fun tappingALevelAgainRemovesItAndClearAllResetsEverything() {
        val viewModel = topic()
        viewModel.onIntent(TopicIntent.TrackChanged("junior"))
        viewModel.onIntent(TopicIntent.LevelToggled(Level.Easy))
        viewModel.onIntent(TopicIntent.LevelToggled(Level.Hard))
        assertEquals(3, viewModel.state.value.activeFilters)
        // One level left, so the single-level value the rest of the app reads is set.
        viewModel.onIntent(TopicIntent.LevelToggled(Level.Hard))
        assertEquals(Level.Easy, viewModel.state.value.filter)

        viewModel.onIntent(TopicIntent.FiltersCleared)
        with(viewModel.state.value) {
            assertEquals(emptySet<Level>(), levels)
            assertNull(track)
            assertEquals(0, activeFilters)
            assertEquals(listOf("k1", "k2", "k3"), shownQuestions.map { it.id })
        }
    }

    @Test
    fun aLevelSavedByAnEarlierVersionIsStillRestored() {
        val savedState = SavedStateHandle(mapOf("filter" to "Hard"))
        assertEquals(setOf(Level.Hard), topic(savedState).state.value.levels)
    }

    @Test
    fun aQuestionOpensWithTheChosenLevels() = runTest {
        val viewModel = topic()
        viewModel.onIntent(TopicIntent.LevelToggled(Level.Hard))
        viewModel.onIntent(TopicIntent.LevelToggled(Level.Easy))
        viewModel.onIntent(TopicIntent.QuestionClicked("k2"))
        assertEquals(
            TopicEffect.OpenQuestion("k2", null, null, setOf(Level.Easy, Level.Hard)),
            viewModel.effects.first(),
        )
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("steppingKeys")
    fun theQuestionScreenStepsThroughTheChosenLevels(key: QuestionKey, total: Int) {
        assertEquals(total, question(key).state.value.total)
    }

    companion object {
        private fun row(name: String, first: Any, second: Any): Arguments =
            Arguments.of(Named.of(name, first), second)

        @JvmStatic
        fun levelChoices() = listOf(
            row("no level shows every question", emptySet<Level>(), listOf("k1", "k2", "k3")),
            row("Easy", setOf(Level.Easy), listOf("k1", "k3")),
            row("Easy and Hard", setOf(Level.Easy, Level.Hard), listOf("k1", "k2", "k3")),
            row("Medium has none", setOf(Level.Medium), emptyList<String>()),
        )

        @JvmStatic
        fun steppingKeys() = listOf(
            row("one level, as before", QuestionKey("k1", level = Level.Easy, visit = 0), 2),
            row("two levels", QuestionKey("k1", visit = 0, levels = listOf(Level.Easy, Level.Hard)), 3),
            row(
                "levels and a track",
                QuestionKey("k1", track = "junior", visit = 0, levels = listOf(Level.Easy, Level.Hard)),
                2,
            ),
        )
    }
}
