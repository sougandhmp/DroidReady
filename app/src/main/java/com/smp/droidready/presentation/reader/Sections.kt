package com.smp.droidready.presentation.reader

import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.InlineParser

/** A heading in the notes that can be jumped to. [item] is its position in the reader list. */
data class Section(val item: Int, val title: String)

/** The sections of the notes: every heading below the topic's own title. */
fun sectionsOf(items: List<ReaderItem>): List<Section> = items.mapIndexedNotNull { index, item ->
    val heading = (item as? ReaderItem.Markdown)?.block as? Block.Heading
    if (heading == null || heading.level < 2) null
    else Section(index, InlineParser.plainText(heading.text).trim())
}

/** The section that [item] is in, or null before the first section. */
fun sectionAt(sections: List<Section>, item: Int): Section? = sections.lastOrNull { it.item <= item }

/**
 * Where "next section" or "previous section" goes from [item]. Back goes to the start of
 * the current section first, as a music player does, and then to the one before it.
 * Null when there is nowhere to go.
 */
fun adjacentSection(sections: List<Section>, item: Int, forward: Boolean): Int? {
    if (forward) return sections.firstOrNull { it.item > item }?.item
    val current = sectionAt(sections, item)
    return when {
        current != null && current.item < item -> current.item
        else -> sections.lastOrNull { it.item < item }?.item ?: if (item > 0) 0 else null
    }
}
