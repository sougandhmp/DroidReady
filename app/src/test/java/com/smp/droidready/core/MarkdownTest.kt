package com.smp.droidready.core

import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.InlineParser
import com.smp.droidready.core.markdown.MarkdownParser
import com.smp.droidready.core.markdown.Span
import com.smp.droidready.domain.model.Level
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {
    private val sample = """
        # Kotlin

        Intro line.

        ```kotlin
        # not a heading
        val a = 1
        ```

        | Q | A |
        | --- | --- |
        | `a | b`? | pipe |

        ### Interview questions

        1. **Why `!!`?** It can **crash**. {Hard}
        2. **`val` vs `var`?** Read-only vs mutable.
    """.trimIndent()

    private val blocks = MarkdownParser.parseNotes(sample)

    @Test
    fun parsesBlocksAndDropsTitle() {
        assertEquals(Block.Paragraph("Intro line."), blocks[0])
        assertEquals(Block.Code("kotlin", "# not a heading\nval a = 1"), blocks[1])
        assertEquals(
            Block.Table(listOf("Q", "A"), listOf(listOf("`a | b`?", "pipe"))),
            blocks[2],
        )
        assertEquals(5, blocks.size)
    }

    @Test
    fun parsesTasks() {
        val tasks = MarkdownParser.parse("- [ ] one\n- [x] two").single() as Block.Tasks
        assertEquals(listOf(false, true), tasks.items.map { it.checked })
    }

    @Test
    fun parsesInlineStyles() {
        assertEquals(
            listOf(
                Span("a "),
                Span("bold ", bold = true),
                Span("x*y", bold = true, code = true),
                Span(" ~1 "),
                Span("it", italic = true),
            ),
            InlineParser.parse("a **bold `x*y`** \\~1 *it*"),
        )
    }

    @Test
    fun keepsUnmatchedMarkersAndOnlyLinksWebUrls() {
        assertEquals("2 * 3 and **open", InlineParser.plainText("2 * 3 and **open"))
        assertEquals("https://a.dev", InlineParser.parse("[a](https://a.dev)").single().url)
        assertEquals(null, InlineParser.parse("[a](intent://x)").first().url)
    }

    @Test
    fun readsTheLevelTagOnNumberedItems() {
        val numbered = blocks.last() as Block.Numbered
        assertEquals(listOf(Level.Hard, null), numbered.items.map { it.level })
        assertEquals("**Why `!!`?** It can **crash**.", numbered.items.first().text)
    }
}
