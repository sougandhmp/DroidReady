package com.smp.droidready.presentation.reader

import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.InlineParser
import com.smp.droidready.domain.repository.Passage

/**
 * What is read aloud, starting at [from]. Each passage's id is the position of its item in
 * the reader, so the item being read can be marked. The words added here are English, as
 * the study content is.
 */
fun passagesFrom(
    items: List<ReaderItem>,
    from: Int,
    announceCode: Boolean = true,
): List<Passage> =
    items.indices.drop(from.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
        .filter { announceCode || (items[it] as? ReaderItem.Markdown)?.block !is Block.Code }
        .map { Passage(it, spokenText(items[it])) }
        .filter { it.text.isNotBlank() }

private fun spokenText(item: ReaderItem): String = when (item) {
    is ReaderItem.Markdown -> spokenText(item.block)
    is ReaderItem.Mistake -> sentences("Common mistake", item.text)
    is ReaderItem.FollowUp -> followUp(item.text, item.bullets)
    is ReaderItem.MistakeAndFollowUp -> sentences(
        "Common mistake", item.mistakeText, followUp(item.followUpText, item.followUpBullets),
    )
}

private fun followUp(text: String?, bullets: List<String>): String =
    sentences("Likely follow-up", text.orEmpty(), *bullets.toTypedArray())

private fun spokenText(block: Block): String = when (block) {
    is Block.Heading -> sentences(block.text)
    is Block.Paragraph -> sentences(block.text)
    is Block.Bullets -> sentences(*block.items.toTypedArray())
    is Block.Numbered -> sentences(*block.items.map { it.text }.toTypedArray())
    is Block.Tasks -> sentences(*block.items.map { it.text }.toTypedArray())
    // Each value is read with its column's name, as the cards on screen show it.
    is Block.Table -> sentences(
        *block.rows.flatMap { row ->
            row.mapIndexed { column, cell ->
                if (column == 0 || row.size <= 2) cell else "${block.header[column]}: $cell"
            }
        }.toTypedArray()
    )
    // Symbols read one by one are no help, so code is only announced.
    is Block.Code -> "There is a code sample here."
}

/** Joins the parts as sentences, so the voice pauses between them. */
private fun sentences(vararg parts: String): String =
    parts.map { InlineParser.plainText(it).trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" ") { if (it.last() in ".?!:;") it else "$it." }
