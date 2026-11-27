package com.smp.droidready.presentation

import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeNarrator
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherExtension
import com.smp.droidready.case
import com.smp.droidready.domain.model.SpeechSpeed
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.Topic
import com.smp.droidready.domain.repository.Narration
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.SaveReadingPositionUseCase
import com.smp.droidready.domain.usecase.SetChecklistItemUseCase
import com.smp.droidready.domain.usecase.SetTopicDoneUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.UpdateSpeechUseCase
import com.smp.droidready.domain.usecase.UpdateTextSizeUseCase
import com.smp.droidready.presentation.navigation.ReaderKey
import com.smp.droidready.presentation.reader.ReaderEffect
import com.smp.droidready.presentation.reader.ReaderIntent
import com.smp.droidready.presentation.reader.ReaderState
import com.smp.droidready.presentation.reader.ReaderViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource

class ReaderViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    /**
     * The notes' title is not shown by the reader, so the items (and blocks) are:
     * 0 intro, 1 "A", 2 one, 3 "B", 4 two.
     */
    private val notes = "# T\n\nIntro.\n\n## A\n\nOne.\n\n## B\n\nTwo."
    private val withNotes = StudyContent(
        topics = listOf(Topic("a", 1, "First", notes), Topic("b", 2, "Second", "Last.")),
    )

    private val content = FakeContentRepository(withNotes)
    private val study = FakeStudyRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()
    private val narrator = FakeNarrator()

    private fun reader(key: ReaderKey = ReaderKey("a")) = ReaderViewModel(
        key, ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
        SetChecklistItemUseCase(study), SetTopicDoneUseCase(study),
        UpdateTextSizeUseCase(settings), OpenTopicUseCase(study),
        SaveReadingPositionUseCase(study), UpdateSpeechUseCase(settings),
        SyncContentUseCase(content, settings, device, device), narrator, main.dispatcher,
    )

    /** Reading from the top, with the voice now at [item]. */
    private fun readingAt(item: Int) = reader().also {
        it.onIntent(ReaderIntent.ReadAloudClicked(0))
        narrator.narration.value = Narration.Reading(item)
    }

    /** The voice can be paused before it says which passage it is on. */
    @ParameterizedTest(name = "started at {0}, voice at {1}: pauses at {2}")
    @CsvSource("0, 2, 2", "3, , 3")
    fun pausingKeepsThePlaceAndResumingReadsFromIt(started: Int, voiceAt: Int?, pausedAt: Int) {
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.ReadAloudClicked(started))
        narrator.narration.value = Narration.Reading(voiceAt)

        viewModel.onIntent(ReaderIntent.PauseClicked)

        with(viewModel.state.value) {
            assertEquals(Triple(false, pausedAt, true), Triple(reading, this.pausedAt, playerShown))
        }
        assertEquals(Narration.Idle, narrator.narration.value)

        viewModel.onIntent(ReaderIntent.ResumeClicked)

        assertEquals(pausedAt, narrator.passages.first().id)
        assertTrue(viewModel.state.value.reading)
        assertNull(viewModel.state.value.pausedAt)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("intentsThatNeedAReading")
    fun playerActionsDoNothingWhenNothingIsBeingRead(intent: ReaderIntent) {
        val viewModel = reader()

        viewModel.onIntent(intent)

        assertEquals(emptyList<Int>(), narrator.passages.map { it.id })
        assertFalse(viewModel.state.value.playerShown)
    }

    class Ending(val paused: Boolean, val intent: ReaderIntent)

    @ParameterizedTest(name = "{0}")
    @MethodSource("endings")
    fun theReadingCanBeEndedAndThePlayerCloses(case: Ending) {
        val viewModel = readingAt(2)
        if (case.paused) viewModel.onIntent(ReaderIntent.PauseClicked)

        viewModel.onIntent(case.intent)

        assertFalse(viewModel.state.value.playerShown)
        assertEquals(Narration.Idle, narrator.narration.value)
    }

    /** New notes move the items about, so the old place means nothing. */
    @ParameterizedTest(name = "paused={0}")
    @CsvSource("false", "true")
    fun changedNotesEndTheReadingAndCloseThePlayer(paused: Boolean) {
        val viewModel = readingAt(2)
        if (paused) viewModel.onIntent(ReaderIntent.PauseClicked)

        content.content.value = withNotes.copy(
            topics = withNotes.topics.map { it.copy(notes = it.notes + "\n\nMore.") },
        )

        assertFalse(viewModel.state.value.playerShown)
        assertEquals(Narration.Idle, narrator.narration.value)
    }

    /** An empty "to" means there is nowhere to go, so the reading is left as it was. */
    @ParameterizedTest(name = "paused={0}, at {1}, forward={2}: reads from {3}")
    @CsvSource(
        "false, 0, true,  1",
        "false, 2, true,  3",
        "false, 4, true,   ",
        "false, 4, false, 3",
        "false, 3, false, 1",
        "false, 1, false, 0",
        "false, 0, false,  ",
        "true,  2, true,  3",
        "true,  2, false, 1",
        "true,  4, true,   ",
    )
    fun skippingMovesToAnotherSection(paused: Boolean, at: Int, forward: Boolean, to: Int?) {
        val viewModel = readingAt(at)
        if (paused) viewModel.onIntent(ReaderIntent.PauseClicked)
        narrator.passages = emptyList()

        viewModel.onIntent(ReaderIntent.SkipSection(forward))

        assertEquals(to, narrator.passages.firstOrNull()?.id)
        // A skip that reads again closes the pause; one with nowhere to go keeps it.
        assertEquals(at.takeIf { paused && to == null }, viewModel.state.value.pausedAt)
    }

    @Test
    fun changingTheSpeedWhilePausedWaitsForResume() {
        val viewModel = readingAt(2)
        viewModel.onIntent(ReaderIntent.PauseClicked)
        narrator.passages = emptyList()

        viewModel.onIntent(ReaderIntent.SpeedClicked)

        assertEquals(emptyList<Int>(), narrator.passages.map { it.id })
        assertEquals(2, viewModel.state.value.pausedAt)
        assertEquals(SpeechSpeed.Slow, settings.settings.value.speech.speed)

        viewModel.onIntent(ReaderIntent.ResumeClicked)
        assertEquals(SpeechSpeed.Slow, narrator.voice?.speed)
        assertEquals(2, narrator.passages.first().id)
    }

    @ParameterizedTest(name = "saved {0}, opened at block {1}: offers {2}")
    @CsvSource(
        "3, 0, 3",
        "4, 0, 4",
        // The notes have since become shorter than the saved place.
        "5, 0, ",
        "0, 0, ",
        " , 0, ",
        "3, 1, ",
    )
    fun theLastPlaceIsOfferedOnlyWhenItIsWorthGoingBackTo(saved: Int?, openedAt: Int, offer: Int?) {
        saved?.let { study.progress.value = StudyProgress(readingPositions = mapOf("a" to it)) }

        val state = reader(ReaderKey("a", openedAt)).state.value

        assertEquals(offer, state.resumeBlock)
        assertEquals(openedAt, state.startAt)
    }

    @Test
    fun theSavedPlaceIsKeptUntilTheOfferIsAnsweredAndNotOfferedAgain() {
        study.progress.value = StudyProgress(readingPositions = mapOf("a" to 3))
        val viewModel = reader()
        fun saved() = study.progress.value.readingPositions["a"]

        viewModel.onIntent(ReaderIntent.PositionChanged(0))
        assertEquals(3, saved())
        assertEquals(3, viewModel.state.value.resumeBlock)

        viewModel.onIntent(ReaderIntent.ResumeDismissed)
        viewModel.onIntent(ReaderIntent.PositionChanged(1))
        assertEquals(1, saved())
        assertNull(viewModel.state.value.resumeBlock)

        // Settling on the same block again writes nothing.
        study.progress.value = study.progress.value.copy(readingPositions = mapOf("a" to 4))
        viewModel.onIntent(ReaderIntent.PositionChanged(1))
        assertEquals(4, saved())
    }

    @Test
    fun theOfferWaitsForTheNotesToArrive() {
        content.content.value = StudyContent()
        study.progress.value = StudyProgress(readingPositions = mapOf("a" to 3))
        val viewModel = reader()
        assertNull(viewModel.state.value.resumeBlock)

        content.content.value = withNotes

        assertEquals(3, viewModel.state.value.resumeBlock)
    }

    class Edit(val intent: ReaderIntent, val shown: ReaderState.() -> Any, val after: Any)

    @ParameterizedTest(name = "{0}")
    @MethodSource("edits")
    fun anEditIsSavedAndShown(case: Edit) {
        val viewModel = reader()
        val before = case.shown(viewModel.state.value)

        viewModel.onIntent(case.intent)

        assertEquals(case.after, case.shown(viewModel.state.value))
        assertTrue(before != case.after)
    }

    @Test
    fun readingOnOpensTheNextTopicAndBackCloses() = runTest {
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.NextClicked)
        assertEquals(ReaderEffect.OpenNotes("b"), viewModel.effects.first())
        assertEquals("b", study.progress.value.lastTopic)

        // The last topic has nothing after it, so only Back asks for anything.
        val last = reader(ReaderKey("b"))
        last.onIntent(ReaderIntent.NextClicked)
        last.onIntent(ReaderIntent.BackClicked)
        assertEquals(ReaderEffect.Close, last.effects.first())
    }

    companion object {
        @JvmStatic
        fun intentsThatNeedAReading() = listOf(
            ReaderIntent.PauseClicked,
            ReaderIntent.ResumeClicked,
            ReaderIntent.SkipSection(forward = true),
        )

        private fun ending(name: String, paused: Boolean, intent: ReaderIntent) =
            case(name, Ending(paused, intent))

        @JvmStatic
        fun endings() = listOf(
            ending("close the player while reading", false, ReaderIntent.StopReading),
            ending("close the player while paused", true, ReaderIntent.StopReading),
            ending("top button while reading", false, ReaderIntent.ReadAloudClicked(0)),
            ending("top button while paused", true, ReaderIntent.ReadAloudClicked(0)),
        )

        private fun edit(
            name: String, intent: ReaderIntent, after: Any, shown: ReaderState.() -> Any,
        ) = case(name, Edit(intent, shown, after))

        @JvmStatic
        fun edits() = listOf(
            edit("checklist item", ReaderIntent.ItemChecked("Item", true), true) {
                isChecked("Item")
            },
            edit("topic done", ReaderIntent.DoneChanged(true), true) { done },
            edit("text size", ReaderIntent.TextSizeChanged(TextSize.Large), TextSize.Large) {
                textSize
            },
        )
    }
}
