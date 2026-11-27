package com.smp.droidready.domain

import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.MarkdownParser
import com.smp.droidready.case
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.SyncError
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.model.Topic
import com.smp.droidready.domain.usecase.SaveReadingPositionUseCase
import com.smp.droidready.domain.usecase.SearchContentUseCase
import com.smp.droidready.domain.usecase.StudyDays
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.sampleContent
import java.util.TimeZone
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource

class RulesTableTest {
    /** Only an automatic check, on mobile data, with content to fall back on, waits. */
    @ParameterizedTest(name = "asked={0} metered={1} wifiOnly={2} empty={3} -> waits={4}")
    @CsvSource(
        "false, true,  true,  false, true",
        "true,  true,  true,  false, false",
        "false, false, true,  false, false",
        "false, true,  false, false, false",
        "false, true,  true,  true,  false",
    )
    fun wifiOnlyHoldsBackOnlyAutomaticDownloads(
        asked: Boolean, metered: Boolean, wifiOnly: Boolean, empty: Boolean, waits: Boolean,
    ) = runTest {
        val content = FakeContentRepository(if (empty) StudyContent() else sampleContent)
        val settings = FakeSettingsRepository().apply { setWifiOnly(wifiOnly) }
        val device = FakeDevice().apply { this.metered = metered }

        val result = SyncContentUseCase(content, settings, device, device)(requested = asked)

        assertEquals(if (waits) SyncResult.WaitingForWifi else SyncResult.UpToDate, result)
        assertEquals(if (waits) 0 else 1, content.syncCount)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syncResults")
    fun widgetsAreRedrawnOnlyForNewContent(case: Pair<SyncResult, Int>) = runTest {
        val (result, refreshes) = case
        val content = FakeContentRepository().apply { this.result = result }
        val device = FakeDevice()

        SyncContentUseCase(content, FakeSettingsRepository(), device, device)(requested = true)

        assertEquals(refreshes, device.widgetRefreshes)
    }

    @ParameterizedTest
    @EnumSource(SyncError::class)
    fun onlyBadContentAndAnOldAppAreNotWorthRetrying(error: SyncError) {
        val permanent = setOf(SyncError.InvalidContent, SyncError.AppTooOld)
        assertEquals(error !in permanent, error.isTemporary)
    }

    @ParameterizedTest(name = "\"{0}\" is {1}")
    @CsvSource("Easy, Easy", "' medium ', Medium", "HARD, Hard", "Expert,", "'',")
    fun levelsAreReadFromTheirNames(name: String, level: Level?) {
        assertEquals(level, Level.of(name))
    }

    @ParameterizedTest(name = "studied {0}, today {1}: streak {2}")
    @CsvSource(
        "'', 10, 0",
        "10, 10, 1",
        "9, 10, 1",
        "8, 10, 0",
        "7 8 9 10, 10, 4",
        "5 6 8 9, 10, 2",
    )
    fun aStreakCountsConsecutiveDaysUpToToday(days: String, today: Long, streak: Int) {
        val studied = days.split(' ').mapNotNull { it.toLongOrNull() }.toSet()
        assertEquals(streak, StudyDays.streak(studied, today))
    }

    /** Day 4 was Monday 5 January 1970, so days 4 to 10 form one week. */
    @ParameterizedTest(name = "day {0}")
    @ValueSource(longs = [4, 7, 10])
    fun aWeekRunsFromMondayToSunday(day: Long) {
        assertEquals((4L..10L).toList(), StudyDays.week(day))
    }

    @ParameterizedTest(name = "{1} at {0} ms is day {2}")
    @CsvSource(
        "0, GMT, 0",
        "86399999, GMT, 0",
        "86400000, GMT, 1",
        "86399999, GMT+01:00, 1",
        "0, GMT-01:00, -1",
    )
    fun todayFollowsTheLocalClock(millis: Long, zone: String, day: Long) {
        assertEquals(day, StudyDays.today(millis, TimeZone.getTimeZone(zone)))
    }

    @ParameterizedTest(name = "block {0} is saved as {1}")
    @CsvSource("-1, 0", "0, 0", "7, 7")
    fun aReadingPositionIsNeverBeforeTheStart(block: Int, saved: Int) = runTest {
        val study = FakeStudyRepository()

        SaveReadingPositionUseCase(study)("kotlin", block)

        assertEquals(saved, study.progress.value.readingPositions["kotlin"])
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("awkwardMarkdown")
    fun awkwardMarkdownIsStillReadAsWritten(case: Pair<String, List<Block>>) {
        val (markdown, blocks) = case
        assertEquals(blocks, MarkdownParser.parse(markdown))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("noteKinds")
    fun searchFindsTextInEveryKindOfNoteBlock(case: Pair<String, String>) {
        val (markdown, heading) = case
        val content = StudyContent(topics = listOf(Topic("a", 1, "A", "## Part\n\n$markdown")))
        val match = SearchContentUseCase()(content).search("needle").notes.single()
        // A heading that matches is its own section.
        assertEquals(heading, match.heading)
    }

    @ParameterizedTest(name = "{0} characters before and {1} after")
    @CsvSource("0, 0, false, false", "80, 0, true, false", "0, 80, false, true", "80, 80, true, true")
    fun aLongSearchMatchIsCutAroundTheWord(
        before: Int, after: Int, cutStart: Boolean, cutEnd: Boolean,
    ) {
        val text = "a".repeat(before) + "needle" + "b".repeat(after)
        val content = StudyContent(topics = listOf(Topic("a", 1, "A", text)))
        val snippet = SearchContentUseCase()(content).search("needle").notes.single().snippet
        assertEquals(cutStart to cutEnd, snippet.startsWith("…") to snippet.endsWith("…"))
    }

    companion object {
        @JvmStatic
        fun syncResults() = listOf(
            SyncResult.Updated(2) to 1,
            SyncResult.UpToDate to 0,
            SyncResult.Failed(SyncError.Server) to 0,
        )

        @JvmStatic
        fun awkwardMarkdown() = listOf(
            case(
                "a table ends the paragraph above it",
                "Intro\n| A |\n|---|\n| x |" to listOf(
                    Block.Paragraph("Intro"),
                    Block.Table(listOf("A"), listOf(listOf("x"))),
                ),
            ),
            case(
                "an escaped pipe stays in its cell",
                "| A | B |\n|---|---|\n| x \\| y | z |" to
                    listOf<Block>(Block.Table(listOf("A", "B"), listOf(listOf("x | y", "z")))),
            ),
            case(
                "a short or long row is fitted to the header",
                "| A | B |\n|---|---|\n| x |\n| 1 | 2 | 3 |" to listOf<Block>(
                    Block.Table(listOf("A", "B"), listOf(listOf("x", ""), listOf("1", "2"))),
                ),
            ),
            case(
                "a pipe line without a divider is text",
                "| not a table |" to listOf<Block>(Block.Paragraph("| not a table |")),
            ),
            case(
                "an unclosed code fence keeps the rest as code",
                "```kotlin\nval a = 1" to listOf<Block>(Block.Code("kotlin", "val a = 1")),
            ),
        )

        @JvmStatic
        fun noteKinds() = listOf(
            case("heading", "### A needle heading" to "A needle heading"),
            case("paragraph", "A **needle** here." to "Part"),
            case("bullets", "- one\n- a needle" to "Part"),
            case("numbered list", "1. one\n2. a needle" to "Part"),
            case("checklist", "- [ ] a needle" to "Part"),
            case("table", "| A | B |\n|---|---|\n| x | needle |" to "Part"),
            case("code", "```kotlin\nval needle = 1\n```" to "Part"),
        )
    }
}
