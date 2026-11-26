package com.smp.droidready.presentation.reader

import com.smp.droidready.presentation.components.SideMargins
import com.smp.droidready.presentation.components.ReadingWidth
import com.smp.droidready.presentation.components.centered
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.presentation.components.IconAction
import com.smp.droidready.presentation.components.MarkdownBlock
import com.smp.droidready.presentation.components.MissingContent
import com.smp.droidready.presentation.components.PrimaryButton
import com.smp.droidready.presentation.components.SecondaryButton
import com.smp.droidready.presentation.components.TextScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.presentation.components.label

/** The full study notes for one topic. */
@Composable
fun ReaderScreen(state: ReaderState, onIntent: (ReaderIntent) -> Unit) {
    val topic = state.topic
    // Wait for the blocks, so the list can open at the requested one.
    if (topic == null || state.blocks.isEmpty()) {
        MissingContent(state.status, { onIntent(ReaderIntent.Retry) }) {
            onIntent(ReaderIntent.BackClicked)
        }
        return
    }
    val items = remember(state.blocks) { buildReaderItems(state.blocks) }
    val targetIndex = remember(state.startAt, items) { findTargetIndex(items, state.startAt) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = targetIndex)
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.centered().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_back, stringResource(R.string.back), {
                onIntent(ReaderIntent.BackClicked)
            })
            Text(
                topic.title,
                Modifier.weight(1f).padding(horizontal = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextSizeMenu(state.textSize) { onIntent(ReaderIntent.TextSizeChanged(it)) }
        }
        TextScale(state.textSize) { SideMargins(ReadingWidth) { side -> LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = side, end = side, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Keys keep each card's open or closed state with its own card.
            items(items, key = { it.rawIndices.first }) { item ->
                when (item) {
                    is ReaderItem.Markdown -> MarkdownBlock(
                        block = item.block,
                        isChecked = state::isChecked,
                        onCheckedChange = { text, checked ->
                            onIntent(ReaderIntent.ItemChecked(text, checked))
                        },
                    )
                    is ReaderItem.Mistake -> CommonMistakeCard(text = item.text)
                    is ReaderItem.FollowUp -> FollowUpCard(
                        text = item.text,
                        bullets = item.bullets,
                    )
                    is ReaderItem.MistakeAndFollowUp -> Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CommonMistakeCard(text = item.mistakeText)
                        FollowUpCard(
                            text = item.followUpText,
                            bullets = item.followUpBullets,
                        )
                    }
                }
            }
            item {
                Column(
                    Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrimaryButton(
                        stringResource(if (state.done) R.string.mark_not_done else R.string.mark_done),
                        { onIntent(ReaderIntent.DoneChanged(!state.done)) },
                        Modifier.fillMaxWidth(),
                    )
                    state.nextTopic?.let { next ->
                        SecondaryButton(
                            stringResource(R.string.next_topic, next.title),
                            { onIntent(ReaderIntent.NextClicked) },
                            Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    } } }
}

@Composable
private fun TextSizeMenu(selected: TextSize, onSelect: (TextSize) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        val description = stringResource(R.string.text_size)
        TextButton(
            onClick = { open = true },
            modifier = Modifier.semantics { contentDescription = description },
        ) {
            Text("Aa", style = MaterialTheme.typography.titleMedium)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            TextSize.entries.forEach { size ->
                DropdownMenuItem(
                    text = { Text(stringResource(size.label())) },
                    onClick = {
                        onSelect(size)
                        open = false
                    },
                    trailingIcon = if (size == selected) {
                        { Icon(painterResource(R.drawable.ic_check), stringResource(R.string.size_selected), Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
