package com.smp.droidready.presentation.components

import com.smp.droidready.core.markdown.Block
import com.smp.droidready.core.markdown.InlineParser
import com.smp.droidready.core.markdown.NumberedItem
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.theme.JetBrainsMono
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

private val QUESTION = Regex("\\*\\*(.+?)\\*\\*\\s+(.+)")

@Composable
fun MarkdownBlock(
    block: Block,
    isChecked: (text: String) -> Boolean,
    onCheckedChange: (text: String, checked: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (block) {
        is Block.Heading -> SectionHeading(block, modifier)

        is Block.Paragraph -> SelectionContainer(modifier) { MarkdownText(block.text) }

        is Block.Bullets -> ListColumn(modifier) {
            block.items.forEach { ListRow("•", it) }
        }

        is Block.Numbered -> {
            val questions = block.items.map { QUESTION.matchEntire(it.text) }
            if (questions.all { it != null }) {
                QuestionBlocks(block.items, questions.filterNotNull(), modifier)
            } else {
                ListColumn(modifier) {
                    block.items.forEach { ListRow("${it.number}.", it.text, it.level) }
                }
            }
        }

        is Block.Tasks -> Column(modifier) {
            block.items.forEach { item ->
                val checked = isChecked(item.text)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = checked,
                            role = Role.Checkbox,
                            onValueChange = { onCheckedChange(item.text, it) },
                        )
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    MarkdownText(item.text)
                }
            }
        }

        is Block.Table -> TableCards(block, modifier)

        is Block.Code -> CodeSurface(block.code, modifier, language = block.language)
    }
}

@Composable
private fun ListColumn(modifier: Modifier, content: @Composable () -> Unit) {
    SelectionContainer(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun ListRow(marker: String, text: String, level: Level? = null) {
    Row {
        Text(marker, Modifier.width(28.dp), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MarkdownText(text)
            level?.let { LevelPill(it) }
        }
    }
}

/** Major sections get a rule above them so the page is easy to scan. */
@Composable
private fun SectionHeading(heading: Block.Heading, modifier: Modifier) {
    val major = heading.level <= 3
    Column(
        modifier.padding(top = if (major) 20.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (major) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MarkdownText(
            heading.text,
            style = if (major) {
                MaterialTheme.typography.headlineSmall
            } else {
                MaterialTheme.typography.titleMedium
            },
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** Numbered "**Question?** Answer." items, with each answer set apart from its question. */
@Composable
private fun QuestionBlocks(
    items: List<NumberedItem>,
    matches: List<MatchResult>,
    modifier: Modifier,
) {
    SelectionContainer(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.zip(matches).forEach { (item, match) ->
                DroidCard(Modifier.fillMaxWidth(), spacing = 10.dp) {
                    MarkdownText(
                        "${item.number}. ${match.groupValues[1]}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MarkdownText(match.groupValues[2])
                    item.level?.let { LevelPill(it) }
                }
            }
        }
    }
}

/** Wide tables don't fit a phone, so each row becomes a card with labelled values. */
@Composable
private fun TableCards(table: Block.Table, modifier: Modifier) {
    SelectionContainer(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            table.rows.forEach { row ->
                DroidCard(Modifier.fillMaxWidth(), spacing = 8.dp) {
                    MarkdownText(row.first(), style = MaterialTheme.typography.titleMedium)
                    row.drop(1).forEachIndexed { index, cell ->
                        // With two columns the label would only repeat on every card.
                        // Otherwise it shares a line with its value to keep rows short.
                        val label = table.header[index + 1]
                        MarkdownText(if (row.size > 2) "**$label:** $cell" else cell)
                    }
                }
            }
        }
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
) {
    val codeBackground = DroidTheme.colors.inlineCodeBackground
    val codeColor = DroidTheme.colors.inlineCodeText
    val linkColor = MaterialTheme.colorScheme.primary
    val text = remember(markdown, codeBackground, codeColor, linkColor) {
        annotate(markdown, codeBackground, codeColor, linkColor)
    }
    Text(text, modifier = modifier, style = style, color = color)
}

private fun annotate(
    markdown: String,
    codeBackground: Color,
    codeColor: Color,
    linkColor: Color,
): AnnotatedString =
    buildAnnotatedString {
        InlineParser.parse(markdown).forEach { span ->
            val spanStyle = SpanStyle(
                fontWeight = if (span.bold) FontWeight.Bold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null,
                fontFamily = if (span.code) JetBrainsMono else null,
                background = if (span.code) codeBackground else Color.Unspecified,
                color = if (span.code) codeColor else Color.Unspecified,
            )
            val url = span.url
            if (url == null) {
                withStyle(spanStyle) { append(span.text) }
            } else {
                val linkStyle = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
                withLink(LinkAnnotation.Url(url, TextLinkStyles(linkStyle))) {
                    withStyle(spanStyle) { append(span.text) }
                }
            }
        }
    }
