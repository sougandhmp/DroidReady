package com.smp.droidready.core.markdown

import com.smp.droidready.domain.model.Level

/** The Markdown blocks used by the content repository. See its README. */
sealed interface Block {
    data class Heading(val level: Int, val text: String) : Block
    data class Paragraph(val text: String) : Block
    data class Bullets(val items: List<String>) : Block
    data class Numbered(val items: List<NumberedItem>) : Block
    data class Tasks(val items: List<TaskItem>) : Block
    data class Table(val header: List<String>, val rows: List<List<String>>) : Block
    data class Code(val language: String, val code: String) : Block
}

data class NumberedItem(val number: Int, val text: String, val level: Level? = null)

data class TaskItem(val checked: Boolean, val text: String)

object MarkdownParser {
    private val HEADING = Regex("(#{1,6}) +(.*)")
    private val TASK = Regex("[-*] \\[([ xX])] +(.*)")
    private val BULLET = Regex("[-*] +(.*)")
    private val NUMBERED = Regex("(\\d+)\\. +(.*)")
    private val LEVEL_TAG = Regex(" *\\{(Easy|Medium|Hard)\\}$")
    private val TABLE_DIVIDER = Regex("\\|?[ :|-]*-[ :|-]*\\|?")

    /** A topic's study notes without the leading "# Title", which the app shows itself. */
    fun parseNotes(markdown: String): List<Block> {
        val blocks = parse(markdown)
        return if ((blocks.firstOrNull() as? Block.Heading)?.level == 1) blocks.drop(1) else blocks
    }

    fun parse(markdown: String): List<Block> {
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<Block>()
        var i = 0

        // Consumes consecutive lines matching [regex].
        fun <T> takeItems(regex: Regex, map: (MatchResult) -> T): List<T> {
            val items = mutableListOf<T>()
            while (i < lines.size) {
                val match = regex.matchEntire(lines[i].trim()) ?: break
                items += map(match)
                i++
            }
            return items
        }

        while (i < lines.size) {
            val line = lines[i].trim()
            val heading = HEADING.matchEntire(line)
            when {
                line.isEmpty() -> i++

                line.startsWith("```") -> {
                    val language = line.removePrefix("```").trim()
                    i++
                    val code = mutableListOf<String>()
                    while (i < lines.size && lines[i].trim() != "```") code += lines[i++]
                    i++ // closing fence
                    blocks += Block.Code(language, code.joinToString("\n"))
                }

                heading != null -> {
                    blocks += Block.Heading(heading.groupValues[1].length, heading.groupValues[2])
                    i++
                }

                isTableStart(lines, i) -> {
                    val header = cells(line)
                    i += 2
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val row = cells(lines[i++].trim())
                        rows += List(header.size) { row.getOrElse(it) { "" } }
                    }
                    blocks += Block.Table(header, rows)
                }

                TASK.matches(line) -> blocks += Block.Tasks(
                    takeItems(TASK) { TaskItem(it.groupValues[1] != " ", it.groupValues[2]) }
                )

                BULLET.matches(line) ->
                    blocks += Block.Bullets(takeItems(BULLET) { it.groupValues[1] })

                NUMBERED.matches(line) -> blocks += Block.Numbered(
                    takeItems(NUMBERED) {
                        val text = it.groupValues[2]
                        val tag = LEVEL_TAG.find(text)
                        NumberedItem(
                            number = it.groupValues[1].toInt(),
                            text = if (tag == null) text else text.substring(0, tag.range.first),
                            level = tag?.let { found -> Level.of(found.groupValues[1]) },
                        )
                    }
                )

                else -> {
                    val text = mutableListOf(line)
                    i++
                    while (i < lines.size && !startsBlock(lines, i)) text += lines[i++].trim()
                    blocks += Block.Paragraph(text.joinToString(" "))
                }
            }
        }
        return blocks
    }

    private fun startsBlock(lines: List<String>, i: Int): Boolean {
        val line = lines[i].trim()
        return line.isEmpty() || line.startsWith("```") || HEADING.matches(line) ||
            BULLET.matches(line) || NUMBERED.matches(line) || isTableStart(lines, i)
    }

    private fun isTableStart(lines: List<String>, i: Int): Boolean =
        lines[i].trim().startsWith("|") && i + 1 < lines.size &&
            TABLE_DIVIDER.matches(lines[i + 1].trim())

    /** Splits a table row, keeping pipes that are escaped or inside inline code. */
    private fun cells(row: String): List<String> {
        val cells = mutableListOf<String>()
        val cell = StringBuilder()
        var inCode = false
        val body = row.removePrefix("|").removeSuffix("|")
        var i = 0
        while (i < body.length) {
            val c = body[i]
            when {
                c == '\\' && body.getOrNull(i + 1) == '|' -> {
                    cell.append('|')
                    i++
                }
                c == '|' && !inCode -> {
                    cells += cell.toString().trim()
                    cell.clear()
                }
                else -> {
                    if (c == '`') inCode = !inCode
                    cell.append(c)
                }
            }
            i++
        }
        cells += cell.toString().trim()
        return cells
    }
}
