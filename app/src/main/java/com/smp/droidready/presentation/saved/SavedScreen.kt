package com.smp.droidready.presentation.saved

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.smp.droidready.presentation.components.SideMargins
import com.smp.droidready.presentation.components.CollectionWidth
import com.smp.droidready.presentation.components.MinCardWidth
import com.smp.droidready.presentation.components.centered
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.smp.droidready.presentation.components.hasVeryLargeText
import com.smp.droidready.presentation.components.EmptyState
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.QuestionCard
import com.smp.droidready.presentation.theme.DroidTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smp.droidready.R

private const val CHART_BAR_HEIGHT = 60

@Composable
fun SavedScreen(
    state: SavedState,
    onIntent: (SavedIntent) -> Unit,
    /** The question showing beside the list, if any. */
    chosenQuestion: String? = null,
) {
    val shown = state.shown
    if (state.nothingYet) {
        NothingSaved(state, onIntent)
        return
    }

    SideMargins(CollectionWidth, Modifier.safeDrawingPadding()) { side ->
    LazyVerticalGrid(
        GridCells.Adaptive(MinCardWidth),
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = side, end = side, top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.your_progress),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            val stats = listOf(
                "${state.masteredCount}" to stringResource(R.string.learned),
                "${state.streak}" to stringResource(R.string.day_streak),
                (state.quizScore?.let { "$it%" } ?: "–") to stringResource(R.string.quiz_score),
            )
            if (hasVeryLargeText()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    stats.forEach { (value, label) -> Stat(value, label, Modifier.fillMaxWidth()) }
                }
            } else {
                Row(
                    Modifier.height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    stats.forEach { (value, label) ->
                        Stat(value, label, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { WeekChart(state.week) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            ListTabs(
                stringResource(R.string.tab_bookmarked, state.bookmarked.size),
                stringResource(R.string.tab_learning, state.learning.size),
                state.showLearning,
                onIntent,
            )
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { EmptyList(state.showLearning, onIntent) }
        }
        items(shown, key = { it.id }) {
            QuestionCard(
                it,
                onClick = { onIntent(SavedIntent.QuestionClicked(it.id)) },
                overline = state.topicTitles[it.topicId].orEmpty(),
                chosen = it.id == chosenQuestion,
                // The Still learning list holds questions that may not be bookmarked.
                bookmarked = state.bookmarked.any { saved -> saved.id == it.id },
                onBookmarkChange = { marked ->
                    onIntent(SavedIntent.BookmarkChanged(it.id, marked))
                },
            )
        }
    }
    }
}

/** Before anything is saved or studied there are no totals worth showing. */
@Composable
private fun NothingSaved(state: SavedState, onIntent: (SavedIntent) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .centered()
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.saved),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
        )
        ListTabs(
            stringResource(R.string.bookmarked),
            stringResource(R.string.still_learning),
            state.showLearning,
            onIntent,
        )
        EmptyList(state.showLearning, onIntent, Modifier.padding(top = 48.dp))
    }
}

@Composable
private fun ListTabs(
    bookmarked: String,
    learning: String,
    showLearning: Boolean,
    onIntent: (SavedIntent) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(DroidTheme.colors.neutralContainer, RoundedCornerShape(14.dp))
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Segment(bookmarked, !showLearning, Modifier.weight(1f)) {
            onIntent(SavedIntent.TabSelected(learning = false))
        }
        Segment(learning, showLearning, Modifier.weight(1f)) {
            onIntent(SavedIntent.TabSelected(learning = true))
        }
    }
}

@Composable
private fun EmptyList(learning: Boolean, onIntent: (SavedIntent) -> Unit, modifier: Modifier = Modifier) {
    EmptyState(
        icon = if (learning) R.drawable.ic_practice else R.drawable.ic_bookmark,
        title = stringResource(
            if (learning) R.string.empty_learning_title else R.string.empty_saved_title
        ),
        body = stringResource(
            if (learning) R.string.empty_learning_body else R.string.empty_saved_body
        ),
        action = stringResource(R.string.browse_topics),
        onAction = { onIntent(SavedIntent.BrowseTopics) },
        modifier = modifier,
    )
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    DroidCard(modifier, padding = PaddingValues(12.dp), spacing = 4.dp) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun WeekChart(week: List<DayActivity>) {
    val days = stringArrayResource(R.array.week_days)
    val names = stringArrayResource(R.array.week_day_names)
    val counts = week.map { it.count }
    val max = counts.max().coerceAtLeast(1)
    val description = stringResource(
        R.string.week_description,
        names.indices.joinToString { "${names[it]} ${counts[it]}" },
    )
    DroidCard(Modifier.fillMaxWidth(), spacing = 12.dp) {
        Text(stringResource(R.string.this_week), style = MaterialTheme.typography.labelLarge)
        // Seven flat bars say nothing, so say what would fill them.
        if (week.all { it.count == 0 }) {
            Text(
                stringResource(R.string.empty_week),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            return@DroidCard
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(88.dp)
                .clearAndSetSemantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            week.forEachIndexed { index, day ->
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .widthIn(max = 28.dp)
                            .fillMaxWidth()
                            .height((CHART_BAR_HEIGHT * counts[index] / max).coerceAtLeast(4).dp)
                            .background(
                                if (day.isToday) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    DroidTheme.colors.chartBar
                                },
                                RoundedCornerShape(6.dp),
                            )
                    )
                    Text(
                        days[index],
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun Segment(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .clip(shape)
            .background(
                if (selected) DroidTheme.colors.segmentSelected
                else DroidTheme.colors.neutralContainer
            )
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}
