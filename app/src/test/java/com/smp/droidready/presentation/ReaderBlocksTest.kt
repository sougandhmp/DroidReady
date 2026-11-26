package com.smp.droidready.presentation

import com.smp.droidready.core.markdown.Block
import com.smp.droidready.presentation.reader.ReaderItem
import com.smp.droidready.presentation.reader.buildReaderItems
import com.smp.droidready.presentation.reader.findTargetIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderBlocksTest {

    @Test
    fun groupsConsecutiveMistakeAndFollowUpWithBullets() {
        val blocks = listOf(
            Block.Heading(3, "1.1 Null safety"),
            Block.Paragraph("Intro text."),
            Block.Paragraph("**Common mistake:** Using `!!` to quiet the compiler."),
            Block.Paragraph("**Follow-ups:**"),
            Block.Bullets(
                listOf(
                    "*Why is `!!` a code smell?* It throws an NPE.",
                    "*`require` vs `check`?* Argument vs state validation.",
                )
            ),
            Block.Heading(3, "1.2 val and var"),
        )

        val items = buildReaderItems(blocks)

        assertEquals(4, items.size)
        assertTrue(items[0] is ReaderItem.Markdown)
        assertTrue(items[1] is ReaderItem.Markdown)

        val pair = items[2] as ReaderItem.MistakeAndFollowUp
        assertEquals("Using `!!` to quiet the compiler.", pair.mistakeText)
        assertEquals(null, pair.followUpText)
        assertEquals(2, pair.followUpBullets.size)
        assertEquals(2..4, pair.rawIndices)

        assertTrue(items[3] is ReaderItem.Markdown)
    }

    @Test
    fun handlesStandaloneMistake() {
        val blocks = listOf(
            Block.Paragraph("**Common mistake:** Forgetting to close streams."),
            Block.Paragraph("Next regular paragraph."),
        )

        val items = buildReaderItems(blocks)

        assertEquals(2, items.size)
        val mistake = items[0] as ReaderItem.Mistake
        assertEquals("Forgetting to close streams.", mistake.text)
        assertEquals(0..0, mistake.rawIndices)
    }

    @Test
    fun handlesStandaloneFollowUpWithInlineText() {
        val blocks = listOf(
            Block.Paragraph("**Follow-ups:** What happens on cancellation?"),
            Block.Bullets(listOf("Child jobs are cancelled.")),
        )

        val items = buildReaderItems(blocks)

        assertEquals(1, items.size)
        val followUp = items[0] as ReaderItem.FollowUp
        assertEquals("What happens on cancellation?", followUp.text)
        assertEquals(listOf("Child jobs are cancelled."), followUp.bullets)
        assertEquals(0..1, followUp.rawIndices)
    }

    @Test
    fun mapsSearchTargetIndicesCorrectly() {
        val blocks = listOf(
            Block.Heading(3, "Title"), // raw 0 -> ui 0
            Block.Paragraph("Intro"), // raw 1 -> ui 1
            Block.Paragraph("**Common mistake:** Oops"), // raw 2 -> ui 2
            Block.Paragraph("**Follow-ups:**"), // raw 3 -> ui 2
            Block.Bullets(listOf("One", "Two")), // raw 4 -> ui 2
            Block.Heading(3, "Next"), // raw 5 -> ui 3
        )

        val items = buildReaderItems(blocks)
        assertEquals(4, items.size)

        assertEquals(0, findTargetIndex(items, 0))
        assertEquals(1, findTargetIndex(items, 1))
        assertEquals(2, findTargetIndex(items, 2))
        assertEquals(2, findTargetIndex(items, 3))
        assertEquals(2, findTargetIndex(items, 4))
        assertEquals(3, findTargetIndex(items, 5))
    }
}
