package com.smp.droidready.presentation

import com.smp.droidready.presentation.reader.sectionsOf
import com.smp.droidready.presentation.reader.sectionAt
import com.smp.droidready.presentation.reader.adjacentSection
import com.smp.droidready.presentation.reader.Section
import com.smp.droidready.domain.usecase.SaveReadingPositionUseCase
import androidx.lifecycle.SavedStateHandle
import com.smp.droidready.presentation.profile.ProfileViewModel
import com.smp.droidready.presentation.profile.ProfileIntent
import com.smp.droidready.domain.model.SpeechSettings
import com.smp.droidready.domain.model.SpeechSpeed
import com.smp.droidready.domain.model.SpeechPitch
import com.smp.droidready.domain.model.SpeechAccent
import com.smp.droidready.domain.usecase.ObserveLastSyncedUseCase
import com.smp.droidready.domain.usecase.GetContentVersionUseCase
import com.smp.droidready.domain.usecase.SaveProfileUseCase
import com.smp.droidready.domain.usecase.SetInterviewDayUseCase
import com.smp.droidready.domain.usecase.SetDailyReminderUseCase
import com.smp.droidready.domain.usecase.UpdateThemeUseCase
import com.smp.droidready.domain.usecase.SetWifiOnlyUseCase
import com.smp.droidready.domain.usecase.SetShowAllDetailsUseCase
import com.smp.droidready.domain.usecase.UpdateSpeechUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeNarrator
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherRule
import com.smp.droidready.core.markdown.MarkdownParser
import com.smp.droidready.data.device.splitForSpeech
import com.smp.droidready.domain.repository.Narration
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.SetChecklistItemUseCase
import com.smp.droidready.domain.usecase.SetTopicDoneUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.UpdateTextSizeUseCase
import com.smp.droidready.presentation.navigation.ReaderKey
import com.smp.droidready.presentation.reader.ReaderEffect
import com.smp.droidready.presentation.reader.ReaderIntent
import com.smp.droidready.presentation.reader.ReaderViewModel
import com.smp.droidready.presentation.reader.buildReaderItems
import com.smp.droidready.presentation.reader.passagesFrom
import com.smp.droidready.sampleContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReadAloudTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val content = FakeContentRepository()
    private val study = FakeStudyRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()
    private val narrator = FakeNarrator()

    private fun reader(key: ReaderKey = ReaderKey("kotlin")) = ReaderViewModel(
        key, ObserveContentUseCase(content), ObserveProgressUseCase(study),
        ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
        SetChecklistItemUseCase(study), SetTopicDoneUseCase(study),
        UpdateTextSizeUseCase(settings), OpenTopicUseCase(study),
        SaveReadingPositionUseCase(study), UpdateSpeechUseCase(settings),
        SyncContentUseCase(content, settings, device, device), narrator, main.dispatcher,
    )

    /** Items: 0 first paragraph, 1 intro, 2 "A", 3 one, 4 "B", 5 two. */
    private fun twoSections() {
        content.content.value = sampleContent.copy(
            topics = sampleContent.topics.map {
                if (it.id == "kotlin") it.copy(notes = "T0.\n\nIntro.\n\n## A\n\nOne.\n\n## B\n\nTwo.") else it
            },
        )
    }

    private fun passages(markdown: String, from: Int = 0) =
        passagesFrom(buildReaderItems(MarkdownParser.parse(markdown)), from)

    @Test
    fun markupIsRemovedAndPartsBecomeSentences() {
        val read = passages("## Null **safety**\n\n- Use `?.`\n- Avoid [`!!`](https://a.b)!")
        assertEquals(listOf("Null safety.", "Use ?. Avoid !!!"), read.map { it.text })
    }

    @Test
    fun codeIsAnnouncedAndTablesNameTheirColumns() {
        val read = passages("```kotlin\nval a = 1\n```\n\n| Kind | Use | Cost |\n|---|---|---|\n| Flow | Streams | Low |")
        assertEquals("There is a code sample here.", read[0].text)
        assertEquals("Flow. Use: Streams. Cost: Low.", read[1].text)
    }

    @Test
    fun readingStartsAtTheItemInViewAndKeepsItsPosition() {
        val read = passages("One.\n\n## Two\n\nThree.", from = 1)
        assertEquals(listOf(1, 2), read.map { it.id })
        // The buttons after the last item are past the end: the last item is read.
        assertEquals(listOf(2), passages("One.\n\n## Two\n\nThree.", from = 99).map { it.id })
        assertTrue(passages("").isEmpty())
    }

    @Test
    fun longTextIsSplitAtSentencesThenWords() {
        assertEquals(listOf("One two.", "Three."), splitForSpeech("One two. Three.", 10))
        assertEquals(listOf("alpha", "beta", "gamma"), splitForSpeech("alpha beta gamma", 6))
        assertEquals(listOf("abcd", "ef"), splitForSpeech("abcdef", 4))
    }

    @Test
    fun theButtonStartsAndStopsReadingAndTheScreenFollows() {
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.ReadAloudClicked(0))
        assertTrue(viewModel.state.value.reading)
        assertTrue(narrator.passages.isNotEmpty())

        narrator.narration.value = Narration.Reading(1)
        assertEquals(1, viewModel.state.value.readingItem)

        viewModel.onIntent(ReaderIntent.ReadAloudClicked(0))
        assertFalse(viewModel.state.value.reading)
        assertNull(viewModel.state.value.readingItem)
    }

    @Test
    fun changedNotesStopTheReading() {
        content.content.value = sampleContent
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.ReadAloudClicked(0))
        content.content.value = sampleContent.copy(
            topics = sampleContent.topics.map { it.copy(notes = it.notes + "\n\nMore.") },
        )
        assertFalse(viewModel.state.value.reading)
    }

    @Test
    fun notesAreReadInTheChosenVoiceAndCodeCanBeLeftOut() = runTest {
        val voice = SpeechSettings(
            speed = SpeechSpeed.Fast, accent = SpeechAccent.British, announceCode = false,
        )
        settings.setSpeech(voice)
        content.content.value = sampleContent.copy(
            topics = sampleContent.topics.map { it.copy(notes = "Before.\n\n```\ncode\n```\n\nAfter.") },
        )
        reader().onIntent(ReaderIntent.ReadAloudClicked(0))
        assertEquals(voice, narrator.voice)
        // Positions still match the reader's items, with the code item left out.
        assertEquals(listOf(0 to "Before.", 2 to "After."), narrator.passages.map { it.id to it.text })
    }

    @Test
    fun profileSavesTheVoiceAndPlaysASampleInIt() {
        val profile = ProfileViewModel(
            SavedStateHandle(), ObserveSettingsUseCase(settings), ObserveSyncStatusUseCase(content),
            ObserveLastSyncedUseCase(content), GetContentVersionUseCase(content),
            SaveProfileUseCase(settings), SetInterviewDayUseCase(settings),
            SetDailyReminderUseCase(settings, device), UpdateThemeUseCase(settings),
            SetWifiOnlyUseCase(settings, device), SetShowAllDetailsUseCase(settings),
            UpdateTextSizeUseCase(settings),
            SyncContentUseCase(content, settings, device, device),
            UpdateSpeechUseCase(settings), narrator, Today { 100 },
        )
        val voice = SpeechSettings(pitch = SpeechPitch.Lower)
        profile.onIntent(ProfileIntent.SpeechChanged(voice))
        assertEquals(voice, profile.state.value.speech)

        profile.onIntent(ProfileIntent.SampleClicked("Sample."))
        assertTrue(profile.state.value.samplePlaying)
        assertEquals(voice, narrator.voice)

        // Changing the voice stops the sample made with the old one.
        profile.onIntent(ProfileIntent.SpeechChanged(SpeechSettings()))
        assertFalse(profile.state.value.samplePlaying)
    }

    @Test
    fun aPhoneThatCannotSpeakSaysSo() = runTest {
        val viewModel = reader()
        narrator.narration.value = Narration.Unavailable
        assertEquals(ReaderEffect.ReadAloudUnavailable, viewModel.effects.first())
    }

    @Test
    fun pausingKeepsThePlayerAndResumesWhereItStopped() {
        twoSections()
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.ReadAloudClicked(0))
        narrator.narration.value = Narration.Reading(2)

        viewModel.onIntent(ReaderIntent.PauseClicked)
        with(viewModel.state.value) {
            assertFalse(reading)
            assertEquals(2, pausedAt)
            assertTrue(playerShown)
        }

        viewModel.onIntent(ReaderIntent.ResumeClicked)
        assertEquals(2, narrator.passages.first().id)
        assertNull(viewModel.state.value.pausedAt)
        assertTrue(viewModel.state.value.reading)

        // The top button, or the player's close, ends it and hides the player.
        viewModel.onIntent(ReaderIntent.PauseClicked)
        viewModel.onIntent(ReaderIntent.StopReading)
        assertFalse(viewModel.state.value.playerShown)
    }

    @Test
    fun skippingMovesBetweenSectionsLikeAMusicPlayer() {
        twoSections()
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.ReadAloudClicked(0))

        narrator.narration.value = Narration.Reading(3)
        viewModel.onIntent(ReaderIntent.SkipSection(forward = true))
        assertEquals(4, narrator.passages.first().id)

        // Back from inside a section goes to its start, then to the section before.
        narrator.narration.value = Narration.Reading(5)
        viewModel.onIntent(ReaderIntent.SkipSection(forward = false))
        assertEquals(4, narrator.passages.first().id)
        narrator.narration.value = Narration.Reading(4)
        viewModel.onIntent(ReaderIntent.SkipSection(forward = false))
        assertEquals(2, narrator.passages.first().id)

        // Past the last section there is nowhere to go, so the reading carries on.
        narrator.narration.value = Narration.Reading(5)
        viewModel.onIntent(ReaderIntent.SkipSection(forward = true))
        assertEquals(2, narrator.passages.first().id)
    }

    @Test
    fun skippingWhilePausedStartsReadingAgain() {
        twoSections()
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.ReadAloudClicked(0))
        narrator.narration.value = Narration.Reading(1)
        viewModel.onIntent(ReaderIntent.PauseClicked)
        viewModel.onIntent(ReaderIntent.SkipSection(forward = true))
        assertEquals(2, narrator.passages.first().id)
        assertNull(viewModel.state.value.pausedAt)
    }

    @Test
    fun speedCyclesIsSavedAndRestartsThePassageInTheNewVoice() {
        val viewModel = reader()
        viewModel.onIntent(ReaderIntent.SpeedClicked)
        assertEquals(SpeechSpeed.Slow, viewModel.state.value.speed)
        assertEquals(SpeechSpeed.Slow, settings.settings.value.speech.speed)

        viewModel.onIntent(ReaderIntent.ReadAloudClicked(0))
        narrator.narration.value = Narration.Reading(1)
        viewModel.onIntent(ReaderIntent.SpeedClicked)
        assertEquals(SpeechSpeed.Normal, narrator.voice?.speed)
        assertEquals(1, narrator.passages.first().id)

        // After the fastest, it goes back to the phone's own speed.
        repeat(3) { viewModel.onIntent(ReaderIntent.SpeedClicked) }
        assertEquals(SpeechSpeed.PhoneDefault, viewModel.state.value.speed)
    }

    @Test
    fun theLastPositionIsOfferedOnceAndNotOverwrittenWhileOffered() = runTest {
        twoSections()
        study.setReadingPosition("kotlin", 2)
        val viewModel = reader()
        assertEquals(2, viewModel.state.value.resumeBlock)

        // The list sits at the top while the offer shows; that must not replace the saved place.
        viewModel.onIntent(ReaderIntent.PositionChanged(0))
        assertEquals(2, study.progress.value.readingPositions["kotlin"])

        viewModel.onIntent(ReaderIntent.ResumeDismissed)
        assertNull(viewModel.state.value.resumeBlock)
        viewModel.onIntent(ReaderIntent.PositionChanged(1))
        assertEquals(1, study.progress.value.readingPositions["kotlin"])

        // A later content change doesn't bring the offer back.
        content.content.value = content.content.value.copy()
        assertNull(viewModel.state.value.resumeBlock)
    }

    @Test
    fun noOfferWhenOpenedAtASearchResultOrAtTheStart() = runTest {
        study.setReadingPosition("kotlin", 2)
        assertNull(reader(ReaderKey("kotlin", block = 1)).state.value.resumeBlock)
        study.setReadingPosition("kotlin", 0)
        assertNull(reader().state.value.resumeBlock)
    }

    @Test
    fun theTopicsQuestionsComeWithTheNotesForTheSidePane() = runTest {
        study.rateQuestion("k1", mastered = true, today = 1)
        study.rateQuestion("k2", mastered = false, today = 1)
        with(reader().state.value) {
            assertEquals(listOf("k1", "k2", "k3"), questions.map { it.id })
            assertEquals(setOf("k1"), mastered)
            assertEquals(setOf("k2"), learning)
            assertTrue(hasQuiz)
        }
    }

    @Test
    fun sectionsAreTheHeadingsBelowTheTitle() {
        val items = buildReaderItems(MarkdownParser.parse("# T\n\nIntro.\n\n## A **bold**\n\nOne.\n\n### B\n\nTwo."))
        val sections = sectionsOf(items)
        assertEquals(listOf(Section(2, "A bold"), Section(4, "B")), sections)
        assertNull(sectionAt(sections, 1))
        assertEquals("A bold", sectionAt(sections, 3)?.title)
        assertEquals(4, adjacentSection(sections, 2, forward = true))
        assertNull(adjacentSection(sections, 4, forward = true))
        assertEquals(0, adjacentSection(sections, 2, forward = false))
        assertNull(adjacentSection(sections, 0, forward = false))
    }

}
