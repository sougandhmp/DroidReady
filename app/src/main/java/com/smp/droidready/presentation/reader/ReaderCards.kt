package com.smp.droidready.presentation.reader

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.core.markdown.Block
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.MarkdownText
import com.smp.droidready.presentation.theme.DroidReadyTheme
import com.smp.droidready.presentation.theme.DroidTheme

val COMMON_MISTAKE_REGEX = Regex(
    """^\*\*Common mistakes?(?::\*\*|\*\*:?)\s*(.*)""",
    RegexOption.IGNORE_CASE,
)

val FOLLOW_UP_REGEX = Regex(
    """^\*\*(?:Likely )?Follow-?ups?(?::\*\*|\*\*:?)\s*(.*)""",
    RegexOption.IGNORE_CASE,
)

sealed interface ReaderItem {
    val rawIndices: IntRange

    data class Markdown(val block: Block, override val rawIndices: IntRange) : ReaderItem
    data class Mistake(val text: String, override val rawIndices: IntRange) : ReaderItem
    data class FollowUp(
        val text: String?,
        val bullets: List<String>,
        override val rawIndices: IntRange,
    ) : ReaderItem
    data class MistakeAndFollowUp(
        val mistakeText: String,
        val followUpText: String?,
        val followUpBullets: List<String>,
        override val rawIndices: IntRange,
    ) : ReaderItem
}

/**
 * Groups consecutive Common Mistake and Follow-up blocks from study notes markdown into
 * dedicated reader items matching the card styling in question details.
 */
fun buildReaderItems(blocks: List<Block>): List<ReaderItem> {
    val items = mutableListOf<ReaderItem>()
    var i = 0
    while (i < blocks.size) {
        val block = blocks[i]
        val mistakeMatch = (block as? Block.Paragraph)?.let {
            COMMON_MISTAKE_REGEX.matchEntire(it.text)
        }
        val followUpMatch = (block as? Block.Paragraph)?.let {
            FOLLOW_UP_REGEX.matchEntire(it.text)
        }

        if (mistakeMatch != null) {
            val mistakeText = mistakeMatch.groupValues[1].trim()
            val nextBlock = blocks.getOrNull(i + 1)
            val nextFollowUpMatch = (nextBlock as? Block.Paragraph)?.let {
                FOLLOW_UP_REGEX.matchEntire(it.text)
            }
            if (nextFollowUpMatch != null) {
                val followUpText = nextFollowUpMatch.groupValues[1].trim().takeIf { it.isNotEmpty() }
                val bulletsBlock = blocks.getOrNull(i + 2) as? Block.Bullets
                if (bulletsBlock != null) {
                    items += ReaderItem.MistakeAndFollowUp(
                        mistakeText = mistakeText,
                        followUpText = followUpText,
                        followUpBullets = bulletsBlock.items,
                        rawIndices = i..(i + 2),
                    )
                    i += 3
                } else {
                    items += ReaderItem.MistakeAndFollowUp(
                        mistakeText = mistakeText,
                        followUpText = followUpText,
                        followUpBullets = emptyList(),
                        rawIndices = i..(i + 1),
                    )
                    i += 2
                }
            } else {
                items += ReaderItem.Mistake(mistakeText, i..i)
                i += 1
            }
        } else if (followUpMatch != null) {
            val followUpText = followUpMatch.groupValues[1].trim().takeIf { it.isNotEmpty() }
            val nextBlock = blocks.getOrNull(i + 1) as? Block.Bullets
            if (nextBlock != null) {
                items += ReaderItem.FollowUp(
                    text = followUpText,
                    bullets = nextBlock.items,
                    rawIndices = i..(i + 1),
                )
                i += 2
            } else {
                items += ReaderItem.FollowUp(
                    text = followUpText,
                    bullets = emptyList(),
                    rawIndices = i..i,
                )
                i += 1
            }
        } else {
            items += ReaderItem.Markdown(block, i..i)
            i += 1
        }
    }
    return items
}

/**
 * Maps a raw markdown block index (e.g. from search results) to the index of the UI item
 * containing that block.
 */
fun findTargetIndex(items: List<ReaderItem>, rawIndex: Int): Int {
    if (rawIndex <= 0) return 0
    val found = items.indexOfFirst { rawIndex in it.rawIndices }
    return if (found >= 0) found else rawIndex.coerceAtMost((items.size - 1).coerceAtLeast(0))
}

@Composable
fun CommonMistakeCard(
    text: String,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = DroidTheme.colors
    DroidCard(
        modifier = modifier.fillMaxWidth().animateContentSize(),
        shape = LargeCardShape,
        padding = PaddingValues(0.dp),
        spacing = 0.dp,
    ) {
        InsightHeader(
            mark = "!",
            badge = colors.warnContainer,
            onBadge = colors.onWarnContainer,
            title = stringResource(R.string.common_mistake),
            peek = stringResource(R.string.peek_mistake),
            open = open,
            onToggle = { open = !open },
        )
        if (open) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                    .background(colors.warnContainer, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SelectionContainer {
                    MarkdownText(
                        markdown = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onWarnContainer,
                    )
                }
            }
        }
    }
}

@Composable
fun FollowUpCard(
    modifier: Modifier = Modifier,
    text: String? = null,
    bullets: List<String> = emptyList(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = DroidTheme.colors
    DroidCard(
        modifier = modifier.fillMaxWidth().animateContentSize(),
        shape = LargeCardShape,
        padding = PaddingValues(0.dp),
        spacing = 0.dp,
    ) {
        InsightHeader(
            mark = "?",
            badge = colors.infoContainer,
            onBadge = colors.onInfoContainer,
            title = stringResource(R.string.likely_follow_up),
            peek = stringResource(R.string.peek_follow_up),
            open = open,
            onToggle = { open = !open },
        )
        if (open) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                    .background(colors.infoContainer, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!text.isNullOrBlank()) {
                            MarkdownText(
                                markdown = text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onInfoContainer,
                            )
                        }
                        if (bullets.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                bullets.forEach { bullet ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "•",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onInfoContainer,
                                        )
                                        MarkdownText(
                                            markdown = bullet,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onInfoContainer,
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.follow_up_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onInfoContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightHeader(
    mark: String,
    badge: Color,
    onBadge: Color,
    title: String,
    peek: String,
    open: Boolean,
    onToggle: () -> Unit,
) {
    val expanded = stringResource(if (open) R.string.expanded else R.string.collapsed)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = expanded }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .defaultMinSize(28.dp, 28.dp)
                .background(badge, CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(mark, color = onBadge, style = MaterialTheme.typography.labelLarge)
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                peek,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron),
            null,
            Modifier.rotate(if (open) -90f else 90f),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ReaderCardsPreview() {
    DroidReadyTheme {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CommonMistakeCard(
                text = "Using `!!` to quiet the compiler. It only moves the crash to runtime.",
            )
            FollowUpCard(
                bullets = listOf(
                    "*Why is `!!` a code smell?* It throws an NPE at runtime; prefer an early return.",
                    "*`require` vs `check`?* `require` validates arguments; `check` validates state.",
                ),
            )
        }
    }
}
