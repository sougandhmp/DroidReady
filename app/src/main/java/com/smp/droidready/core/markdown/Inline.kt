package com.smp.droidready.core.markdown

/** A run of text with the same inline styling. */
data class Span(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val url: String? = null,
)

object InlineParser {
    private const val ESCAPABLE = "\\`*_{}[]()#+-.!~|<>"

    fun parse(text: String): List<Span> = parse(text, Span(""))

    /** The text with all inline Markdown removed. */
    fun plainText(text: String): String = parse(text).joinToString("") { it.text }

    private fun parse(text: String, style: Span): List<Span> {
        val spans = mutableListOf<Span>()
        val plain = StringBuilder()
        var i = 0

        fun flush() {
            if (plain.isNotEmpty()) {
                spans += style.copy(text = plain.toString())
                plain.clear()
            }
        }

        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length && text[i + 1] in ESCAPABLE) {
                plain.append(text[i + 1])
                i += 2
                continue
            }
            if (c == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i) {
                    flush()
                    spans += style.copy(text = text.substring(i + 1, end), code = true)
                    i = end + 1
                    continue
                }
            }
            if (text.startsWith("**", i)) {
                val end = closing(text, "**", i + 2)
                if (end > i + 2) {
                    flush()
                    spans += parse(text.substring(i + 2, end), style.copy(bold = true))
                    i = end + 2
                    continue
                }
            } else if (c == '*' && text.getOrNull(i + 1)?.isWhitespace() == false) {
                val end = closing(text, "*", i + 1)
                if (end > i + 1 && !text[end - 1].isWhitespace()) {
                    flush()
                    spans += parse(text.substring(i + 1, end), style.copy(italic = true))
                    i = end + 1
                    continue
                }
            }
            if (c == '[') {
                val middle = text.indexOf("](", i + 1)
                val end = if (middle > i) text.indexOf(')', middle + 2) else -1
                if (end > middle && middle > i) {
                    val url = text.substring(middle + 2, end)
                    // Only web links are clickable; content cannot launch other schemes.
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        flush()
                        spans += parse(text.substring(i + 1, middle), style.copy(url = url))
                        i = end + 1
                        continue
                    }
                }
            }
            plain.append(c)
            i++
        }
        flush()
        return spans
    }

    /** Index of the next [marker] that is not escaped or inside inline code, or -1. */
    private fun closing(text: String, marker: String, from: Int): Int {
        var i = from
        while (i < text.length) {
            when {
                text[i] == '\\' -> i += 2
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    i = if (end < 0) i + 1 else end + 1
                }
                text.startsWith(marker, i) -> {
                    // A single "*" must not match half of a "**" pair.
                    if (marker == "*" && text.startsWith("**", i)) i += 2 else return i
                }
                else -> i++
            }
        }
        return -1
    }
}
