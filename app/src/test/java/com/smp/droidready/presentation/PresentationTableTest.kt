package com.smp.droidready.presentation

import androidx.lifecycle.SavedStateHandle
import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherExtension
import com.smp.droidready.case
import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.MarkdownParser
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.SyncError
import com.smp.droidready.domain.model.SyncStatus
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.presentation.components.label
import com.smp.droidready.presentation.navigation.TopicKey
import com.smp.droidready.presentation.reader.ReaderItem
import com.smp.droidready.presentation.reader.buildReaderItems
import com.smp.droidready.presentation.reader.findTargetIndex
import com.smp.droidready.presentation.reader.passagesFrom
import com.smp.droidready.presentation.saved.SavedEffect
import com.smp.droidready.presentation.saved.SavedIntent
import com.smp.droidready.presentation.saved.SavedViewModel
import com.smp.droidready.presentation.topic.TopicEffect
import com.smp.droidready.presentation.topic.TopicIntent
import com.smp.droidready.presentation.topic.TopicViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource

class PresentationTableTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val content = FakeContentRepository()
    private val study = FakeStudyRepository()
    private val device = FakeDevice()

    private fun topic(savedState: SavedStateHandle = SavedStateHandle()) = TopicViewModel(
        TopicKey("kotlin"), savedState, ObserveContentUseCase(content),
        ObserveProgressUseCase(study), ObserveSyncStatusUseCase(content),
        SyncContentUseCase(content, FakeSettingsRepository(), device, device),
        SetBookmarkUseCase(study),
    )

    private fun saved(savedState: SavedStateHandle = SavedStateHandle()) = SavedViewModel(
        savedState, ObserveContentUseCase(content), ObserveProgressUseCase(study), Today { 100 },
        SetBookmarkUseCase(study),
    )

    @ParameterizedTest(name = "{0}")
    @MethodSource("topicEffects")
    fun aTopicActionAsksForTheRightScreen(case: Pair<TopicIntent, TopicEffect>) = runTest {
        val (intent, effect) = case
        val viewModel = topic()
        viewModel.onIntent(intent)
        assertEquals(effect, viewModel.effects.first())
    }

    @ParameterizedTest(name = "level {0} shows {1}")
    @CsvSource("Easy, k1 k3", "Hard, k2", "Medium, ''", ", k1 k2 k3")
    fun theLevelFilterNarrowsTheListAndIsRestored(level: Level?, ids: String) {
        val savedState = SavedStateHandle()
        topic(savedState).onIntent(TopicIntent.FilterChanged(level))

        val restored = topic(savedState).state.value

        assertEquals(level, restored.filter)
        assertEquals(ids.split(' ').filter { it.isNotEmpty() }, restored.shownQuestions.map { it.id })
    }

    @Test
    fun aTopicCanBeBookmarkedFilteredByTrackAndRetried() {
        val savedState = SavedStateHandle()
        val viewModel = topic(savedState)

        viewModel.onIntent(TopicIntent.BookmarkChanged("k2", true))
        viewModel.onIntent(TopicIntent.TrackChanged("senior"))
        viewModel.onIntent(TopicIntent.Retry)

        assertEquals(setOf("k2"), viewModel.state.value.bookmarks)
        assertEquals("senior", topic(savedState).state.value.track)
        assertEquals(1, content.syncCount)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("savedEffects")
    fun aSavedActionAsksForTheRightScreen(case: Pair<SavedIntent, SavedEffect>) = runTest {
        val (intent, effect) = case
        val viewModel = saved()
        viewModel.onIntent(intent)
        assertEquals(effect, viewModel.effects.first())
    }

    @ParameterizedTest(name = "learning tab={0}")
    @CsvSource("false, k1", "true, k2")
    fun theSelectedSavedTabShowsItsListAndIsRestored(learning: Boolean, id: String) = runTest {
        study.setBookmarked("k1", true)
        study.progress.value = study.progress.value.copy(learning = setOf("k2"))
        val savedState = SavedStateHandle()
        saved(savedState).onIntent(SavedIntent.TabSelected(learning))

        assertEquals(listOf(id), saved(savedState).state.value.shown.map { it.id })
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syncStatuses")
    fun contentStatusFollowsTheSync(case: Triple<SyncStatus, Boolean, SyncError?>) {
        val (sync, syncing, error) = case
        val status = ContentStatus(loaded = true).with(sync)
        assertEquals(syncing to error, status.syncing to status.error)
        assertEquals(syncing, status.busy)
    }

    @ParameterizedTest(name = "{0} of {1}, notes read={2}")
    @CsvSource("0, 0, false, 0.0", "0, 0, true, 1.0", "1, 4, false, 0.25", "0, 4, true, 0.0")
    fun progressCountsQuestionsOrElseTheNotes(
        mastered: Int, questions: Int, read: Boolean, fraction: Float,
    ) {
        assertEquals(fraction, TopicProgress("a", "A", mastered, questions, read).fraction)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spokenNotes")
    fun eachKindOfNoteIsReadAsSentences(case: Pair<String, String>) {
        val (markdown, spoken) = case
        val read = passagesFrom(buildReaderItems(MarkdownParser.parse(markdown)), from = 0)
        assertEquals(spoken, read.joinToString(" ") { it.text })
    }

    /** Each way the notes write a card, and what is and isn't pulled into it. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("noteCards")
    fun mistakesAndFollowUpsBecomeCards(case: Pair<String, List<ReaderItem>>) {
        val (markdown, items) = case
        assertEquals(items, buildReaderItems(MarkdownParser.parse(markdown)))
    }

    @ParameterizedTest(name = "block {0} of empty notes")
    @CsvSource("0", "3")
    fun emptyNotesAlwaysOpenAtTheTop(block: Int) {
        assertEquals(0, findTargetIndex(emptyList(), block))
    }

    @ParameterizedTest(name = "block {0} is item {1}")
    @CsvSource("-1, 0", "0, 0", "1, 1", "2, 1", "3, 2", "99, 2")
    fun aSearchResultOpensTheItemHoldingItsBlock(block: Int, item: Int) {
        // Blocks 1 and 2 are shown together as one follow-up card.
        val items = buildReaderItems(
            MarkdownParser.parse("Intro.\n\n**Follow-up:**\n\n- Why?\n\nEnd."),
        )
        assertEquals(item, findTargetIndex(items, block))
    }

    @ParameterizedTest
    @EnumSource(TextSize::class)
    fun everyTextSizeHasItsOwnLabel(size: TextSize) {
        val others = TextSize.entries.filter { it != size }.map { it.label() }
        assertNull(others.firstOrNull { it == size.label() })
    }

    companion object {
        @JvmStatic
        fun topicEffects() = listOf(
            TopicIntent.QuestionClicked("k2") to TopicEffect.OpenQuestion("k2", null, null),
            TopicIntent.PracticeClicked to TopicEffect.OpenQuiz("kotlin", null),
            TopicIntent.NotesClicked to TopicEffect.OpenNotes("kotlin"),
            TopicIntent.BackClicked to TopicEffect.Close,
        )

        @JvmStatic
        fun savedEffects() = listOf(
            SavedIntent.QuestionClicked("k1") to SavedEffect.OpenQuestion("k1"),
            SavedIntent.BrowseTopics to SavedEffect.OpenTopics,
        )

        @JvmStatic
        fun syncStatuses() = listOf(
            Triple<SyncStatus, Boolean, SyncError?>(SyncStatus.Idle, false, null),
            Triple<SyncStatus, Boolean, SyncError?>(SyncStatus.Syncing, true, null),
            Triple<SyncStatus, Boolean, SyncError?>(
                SyncStatus.Failed(SyncError.Server), false, SyncError.Server,
            ),
        )

        private fun paragraph(text: String, at: Int) =
            ReaderItem.Markdown(Block.Paragraph(text), at..at)

        @JvmStatic
        fun noteCards() = listOf(
            case(
                "plural mistakes, colon outside the bold",
                "**Common mistakes**: Two." to listOf<ReaderItem>(ReaderItem.Mistake("Two.", 0..0)),
            ),
            case(
                "likely follow-up with its text and no list",
                "**Likely follow-up:** Why?\n\nEnd." to
                    listOf(ReaderItem.FollowUp("Why?", emptyList(), 0..0), paragraph("End.", 1)),
            ),
            case(
                "follow-up as the last block, without a hyphen or text",
                "**Followups:**" to listOf<ReaderItem>(ReaderItem.FollowUp(null, emptyList(), 0..0)),
            ),
            case(
                "mistake then follow-up without a list",
                "**Common mistake:** Slip.\n\n**follow-up:** Next?\n\nEnd." to listOf(
                    ReaderItem.MistakeAndFollowUp("Slip.", "Next?", emptyList(), 0..1),
                    paragraph("End.", 2),
                ),
            ),
            case(
                "a list right after a mistake stays on its own",
                "**Common mistake:** Slip.\n\n- Item" to listOf(
                    ReaderItem.Mistake("Slip.", 0..0),
                    ReaderItem.Markdown(Block.Bullets(listOf("Item")), 1..1),
                ),
            ),
            case(
                "the words in the middle of a sentence are plain text",
                "A **Common mistake:** here." to
                    listOf<ReaderItem>(paragraph("A **Common mistake:** here.", 0)),
            ),
        )

        @JvmStatic
        fun spokenNotes() = listOf(
            "A paragraph" to "A paragraph.",
            "1. First\n2. Second?" to "First. Second?",
            "- [ ] Task" to "Task.",
            "| Name | Use |\n|---|---|\n| Flow | Streams |" to "Flow. Streams.",
            "**Common mistake:** Forgetting." to "Common mistake. Forgetting.",
            "**Follow-up:**\n\n- Why?" to "Likely follow-up. Why?",
            "**Common mistake:** Slip.\n\n**Follow-up:** Next?" to
                "Common mistake. Slip. Likely follow-up. Next?",
        )
    }
}
