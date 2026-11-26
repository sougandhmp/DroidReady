package com.smp.droidready.core.code

enum class TokenType { Keyword, Type, Text, Comment, Number, Annotation }

/** Characters from [start] up to, but not including, [end]. */
data class Token(val start: Int, val end: Int, val type: TokenType)

/**
 * A small highlighter for short study snippets. It recognises words and literals; it
 * doesn't parse the language. Anything it doesn't recognise keeps the plain colour.
 */
object SyntaxHighlighter {
    private val kotlinWords = setOf(
        "abstract", "actual", "annotation", "as", "break", "by", "catch", "class", "companion",
        "const", "constructor", "continue", "crossinline", "data", "do", "else", "enum", "expect",
        "external", "false", "final", "finally", "for", "fun", "get", "if", "import", "in",
        "infix", "init", "inline", "inner", "interface", "internal", "is", "it", "lateinit",
        "noinline", "null", "object", "open", "operator", "out", "override", "package",
        "private", "protected", "public", "reified", "return", "sealed", "set", "super",
        "suspend", "tailrec", "this", "throw", "true", "try", "typealias", "val", "value",
        "var", "vararg", "when", "where", "while",
    )

    fun highlight(code: String, language: String): List<Token> = when (language.lowercase()) {
        "kotlin", "kt", "kts", "java", "gradle" -> scan(code, kotlinWords, hashComments = false)
        "toml", "properties", "yaml", "yml", "proguard" ->
            scan(code, setOf("true", "false"), hashComments = true)
        "xml" -> markup(code)
        else -> emptyList()
    }

    private val xmlParts = Regex(
        "(?<comment><!--[\\s\\S]*?(-->|$))|(?<text>\"[^\"\n]*\")|(?<tag></?[A-Za-z][\\w:.-]*|/?>)"
    )

    private fun markup(code: String): List<Token> = xmlParts.findAll(code).map {
        val type = when {
            it.value.startsWith("<!--") -> TokenType.Comment
            it.value.startsWith("\"") -> TokenType.Text
            else -> TokenType.Keyword
        }
        Token(it.range.first, it.range.last + 1, type)
    }.toList()

    private fun scan(code: String, keywords: Set<String>, hashComments: Boolean): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0

        fun add(end: Int, type: TokenType) {
            tokens += Token(i, end, type)
            i = end
        }

        // The index after the closing [quote], or the end of the line if it isn't closed.
        fun quoted(quote: Char): Int {
            var j = i + 1
            while (j < code.length && code[j] != '\n') {
                if (code[j] == '\\') j++ else if (code[j] == quote) return j + 1
                j++
            }
            return j.coerceAtMost(code.length)
        }

        fun until(marker: String, from: Int): Int {
            val at = code.indexOf(marker, from)
            return if (at < 0) code.length else at + marker.length
        }

        fun lineEnd() = code.indexOf('\n', i).let { if (it < 0) code.length else it }

        fun wordEnd(from: Int): Int {
            var j = from
            while (j < code.length && (code[j].isLetterOrDigit() || code[j] == '_')) j++
            return j
        }

        while (i < code.length) {
            val c = code[i]
            when {
                hashComments && c == '#' -> add(lineEnd(), TokenType.Comment)
                !hashComments && code.startsWith("//", i) -> add(lineEnd(), TokenType.Comment)
                !hashComments && code.startsWith("/*", i) ->
                    add(until("*/", i + 2), TokenType.Comment)
                code.startsWith("\"\"\"", i) -> add(until("\"\"\"", i + 3), TokenType.Text)
                c == '"' || c == '\'' -> add(quoted(c), TokenType.Text)
                c == '@' && code.getOrNull(i + 1)?.isLetter() == true ->
                    add(wordEnd(i + 1), TokenType.Annotation)
                c.isDigit() -> {
                    var j = i
                    while (j < code.length && (code[j].isLetterOrDigit() || code[j] == '_' ||
                            // A dot belongs to the number only before another digit.
                            (code[j] == '.' && code.getOrNull(j + 1)?.isDigit() == true))
                    ) {
                        j++
                    }
                    add(j, TokenType.Number)
                }
                c.isLetter() || c == '_' -> {
                    val end = wordEnd(i)
                    val word = code.substring(i, end)
                    when {
                        word in keywords -> add(end, TokenType.Keyword)
                        !hashComments && word.first().isUpperCase() -> add(end, TokenType.Type)
                        else -> i = end
                    }
                }
                else -> i++
            }
        }
        return tokens
    }
}
