package com.smp.droidready.domain.usecase

import javax.inject.Inject
import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.InlineParser
import com.smp.droidready.core.markdown.MarkdownParser
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.StudyContent

data class NoteMatch(
    val topicId: String,
    val topicTitle: String,
    val heading: String,
    val snippet: String,
    /** Index of the matching block in the topic's notes, for scrolling to it. */
    val blockIndex: Int,
)

data class SearchResults(
    val questions: List<Question> = emptyList(),
    val notes: List<NoteMatch> = emptyList(),
)

/** Creates an index once per content version, so each keystroke only has to match text. */
class SearchContentUseCase @Inject constructor() {
    operator fun invoke(content: StudyContent): SearchIndex = SearchIndex(content)
}

class SearchIndex(content: StudyContent) {
    private class Line(val topicId: String, val title: String, val heading: String,
                       val blockIndex: Int, val texts: List<String>)

    private val questions = content.questions.map {
        Triple(it, InlineParser.plainText(it.text), InlineParser.plainText(it.answer))
    }

    private val lines: List<Line> = content.topics.flatMap { topic ->
        var heading = ""
        MarkdownParser.parseNotes(topic.notes).mapIndexed { index, block ->
            if (block is Block.Heading) heading = InlineParser.plainText(block.text)
            Line(topic.id, topic.title, heading, index, texts(block))
        }
    }

    /** Question matches in the question text come before matches in the answer. */
    fun search(query: String): SearchResults {
        val needle = query.trim()
        if (needle.length < MIN_QUERY) return SearchResults()
        val (inText, rest) = questions.partition { it.second.contains(needle, ignoreCase = true) }
        val inAnswer = rest.filter { it.third.contains(needle, ignoreCase = true) }
        return SearchResults(
            questions = (inText + inAnswer).map { it.first },
            notes = lines.asSequence().mapNotNull { line ->
                line.texts.firstOrNull { it.contains(needle, ignoreCase = true) }?.let {
                    NoteMatch(line.topicId, line.title, line.heading, snippet(it, needle), line.blockIndex)
                }
            }.take(MAX_NOTES).toList(),
        )
    }

    private fun texts(block: Block): List<String> = when (block) {
        is Block.Heading -> listOf(InlineParser.plainText(block.text))
        is Block.Paragraph -> listOf(InlineParser.plainText(block.text))
        is Block.Bullets -> block.items.map(InlineParser::plainText)
        is Block.Numbered -> block.items.map { InlineParser.plainText(it.text) }
        is Block.Tasks -> block.items.map { InlineParser.plainText(it.text) }
        is Block.Table -> (listOf(block.header) + block.rows).map { row ->
            row.joinToString(" · ") { InlineParser.plainText(it) }
        }
        is Block.Code -> block.code.split("\n")
    }

    private fun snippet(text: String, needle: String): String {
        val at = text.indexOf(needle, ignoreCase = true)
        val start = (at - CONTEXT).coerceAtLeast(0)
        val end = (at + needle.length + CONTEXT).coerceAtMost(text.length)
        return (if (start > 0) "…" else "") + text.substring(start, end).trim() +
            (if (end < text.length) "…" else "")
    }

    companion object {
        const val MIN_QUERY = 2
        private const val MAX_NOTES = 60
        private const val CONTEXT = 60
    }
}
