package com.smp.droidready.domain

import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.core.code.SyntaxHighlighter
import com.smp.droidready.core.code.TokenType
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.model.Tracks
import com.smp.droidready.domain.usecase.QuestionOfTheDayUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.presentation.ProblemReport
import com.smp.droidready.presentation.components.formatReviewDate
import java.net.URLDecoder
import java.util.Locale
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityTest {
    private fun question(id: String, vararg tracks: String) =
        Question(id, "t", "?", "a", null, tracks.toList())

    @Test
    fun knownTracksComeFirstAndNewOnesFollow() {
        val questions = listOf(
            question("a", "zeta-set", "system-design"),
            question("b", "senior", "acme"),
            question("c", "junior", "senior"),
        )
        assertEquals(
            listOf("junior", "senior", "system-design", "acme", "zeta-set"),
            Tracks.of(questions),
        )
        assertEquals("System design", Tracks.label("system-design"))
    }

    @Test
    fun questionOfTheDayIsStableAndChanges() {
        val pick = QuestionOfTheDayUseCase()
        val all = (1..50).map { question("q$it") }
        assertEquals(pick(all, 100), pick(all.reversed(), 100))
        assertTrue((100L..130L).map { pick(all, it)!!.id }.distinct().size > 10)
        assertNull(pick(emptyList(), 100))
    }

    @Test
    fun widgetIsRedrawnOnlyWhenContentChanges() = runTest {
        val content = FakeContentRepository()
        val device = FakeDevice()
        val sync = SyncContentUseCase(content, FakeSettingsRepository(), device, device)
        sync(requested = true)
        assertEquals(0, device.widgetRefreshes)
        content.result = SyncResult.Updated(2)
        sync(requested = true)
        assertEquals(1, device.widgetRefreshes)
    }

    private fun tokens(code: String, language: String = "kotlin") =
        SyntaxHighlighter.highlight(code, language).map { it.type to code.substring(it.start, it.end) }

    @Test
    fun highlightsKotlin() {
        assertEquals(
            listOf(
                TokenType.Annotation to "@Test",
                TokenType.Keyword to "val",
                TokenType.Type to "String",
                TokenType.Text to "\"// not a comment \\\" fun\"",
                TokenType.Number to "1.5f",
                TokenType.Comment to "// val",
            ),
            tokens("@Test val x: String = \"// not a comment \\\" fun\" + 1.5f // val"),
        )
    }

    @Test
    fun highlighterCopesWithUnfinishedCodeAndOtherLanguages() {
        listOf("\"open", "'", "/* open", "\"\"\"open", "\"ends with \\").forEach { code ->
            SyntaxHighlighter.highlight(code, "kotlin").forEach { assertTrue(it.end <= code.length) }
        }
        assertEquals(listOf(TokenType.Number to "1", TokenType.Number to "10"), tokens("1..10"))
        assertEquals(
            listOf(TokenType.Text to "\"2.0\"", TokenType.Comment to "# note"),
            tokens("agp = \"2.0\" # note", "toml"),
        )
        assertEquals(TokenType.Comment, tokens("<!-- hi --><a b=\"c\"/>", "xml").first().first)
        assertEquals(emptyList<Any>(), tokens("val | fun", "text"))
    }

    @Test
    fun reportLinkIsEncodedAndIdentifiesOnlyTheQuestion() {
        val url = ProblemReport.url("kotlin-1", "Kotlin & Java", "Why `!!` #1?")
        assertTrue(url.startsWith(ProblemReport.NEW_ISSUE + "?title="))
        assertEquals(1, url.count { it == '&' })
        assertTrue('#' !in url && ' ' !in url)
        val body = URLDecoder.decode(url.substringAfter("&body="), "UTF-8")
        assertTrue("Why `!!` #1?" in body && "Kotlin & Java" in body && "kotlin-1" in body)
    }

    @Test
    fun reviewDatesAreFormattedAndBadOnesHidden() {
        assertEquals("27 Nov 2026", formatReviewDate("2026-11-27", Locale.UK))
        assertNull(formatReviewDate("2026-02-30", Locale.UK))
        assertNull(formatReviewDate("yesterday", Locale.UK))
    }
}
