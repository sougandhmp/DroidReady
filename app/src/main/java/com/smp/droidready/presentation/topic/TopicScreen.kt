package com.smp.droidready.presentation.topic

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.smp.droidready.presentation.components.SideMargins
import com.smp.droidready.presentation.components.CollectionWidth
import com.smp.droidready.presentation.components.MinCardWidth
import com.smp.droidready.presentation.components.centered
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.presentation.TopicProgress
import com.smp.droidready.presentation.components.ChipRow
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.EmptyState
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.IconAction
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.MissingContent
import com.smp.droidready.presentation.components.Pill
import com.smp.droidready.presentation.components.ProgressBar
import com.smp.droidready.presentation.components.QuestionCard
import com.smp.droidready.presentation.components.label
import com.smp.droidready.presentation.theme.DroidReadyTheme
import com.smp.droidready.presentation.theme.DroidTheme

@Composable
fun TopicScreen(
    state: TopicState,
    onIntent: (TopicIntent) -> Unit,
    /** The question showing beside the list, if any. */
    chosenQuestion: String? = null,
) {
    val topic = state.topic
    if (topic == null) {
        MissingContent(state.status, { onIntent(TopicIntent.Retry) }) {
            onIntent(TopicIntent.BackClicked)
        }
        return
    }

    val shown = state.shownQuestions
    val hasFilters = state.filter != null

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(
            hasQuiz = state.hasQuiz,
            onBack = { onIntent(TopicIntent.BackClicked) },
            onPractice = { onIntent(TopicIntent.PracticeClicked) },
        )

        SideMargins(CollectionWidth) { side ->
        LazyVerticalGrid(
            GridCells.Adaptive(MinCardWidth),
            contentPadding = PaddingValues(start = side, end = side, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TopicHeaderCard(topic = topic)
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                NotesCard(
                    notesRead = topic.notesRead,
                    onClick = { onIntent(TopicIntent.NotesClicked) },
                )
            }

            if (state.questions.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    QuestionsSectionHeader(
                        shownCount = shown.size,
                        totalCount = state.questions.size,
                        hasActiveFilters = hasFilters,
                        onClearFilters = {
                            onIntent(TopicIntent.FilterChanged(null))
                        },
                    )
                }

                if (state.hasLevels) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LevelFilter(
                            selected = state.filter,
                            onSelect = { onIntent(TopicIntent.FilterChanged(it)) },
                        )
                    }
                }
            }

            if (shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    if (state.questions.isEmpty()) {
                        EmptyState(
                            icon = R.drawable.ic_book,
                            title = stringResource(R.string.study_notes),
                            body = stringResource(R.string.no_questions),
                            action = stringResource(R.string.read_notes),
                            onAction = { onIntent(TopicIntent.NotesClicked) },
                        )
                    } else {
                        EmptyState(
                            icon = R.drawable.ic_search,
                            title = stringResource(R.string.no_matching),
                            body = stringResource(R.string.no_matching_body),
                            action = stringResource(R.string.clear_filters),
                            onAction = {
                                onIntent(TopicIntent.FilterChanged(null))
                            },
                        )
                    }
                }
            }

            items(shown, key = { it.id }) { question ->
                QuestionCard(
                    question = question,
                    onClick = { onIntent(TopicIntent.QuestionClicked(question.id)) },
                    learned = question.id in state.mastered,
                    chosen = question.id == chosenQuestion,
                    bookmarked = question.id in state.bookmarks,
                    onBookmarkChange = { onIntent(TopicIntent.BookmarkChanged(question.id, it)) },
                )
            }
        }
        }
    }
}

@Composable
private fun TopBar(
    hasQuiz: Boolean,
    onBack: () -> Unit,
    onPractice: () -> Unit,
) {
    Row(
        Modifier
            .centered(CollectionWidth)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            icon = R.drawable.ic_back,
            description = stringResource(R.string.back),
            onClick = onBack,
        )
        if (hasQuiz) {
            Surface(
                onClick = onPractice,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(end = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bolt),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.practice),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopicHeaderCard(topic: TopicProgress) {
    val animatedProgress by animateFloatAsState(
        targetValue = topic.fraction,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "topicProgress",
    )

    DroidCard(
        modifier = Modifier.fillMaxWidth(),
        shape = LargeCardShape,
        padding = PaddingValues(20.dp),
        spacing = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow(
                text = stringResource(R.string.topics),
                color = MaterialTheme.colorScheme.primary,
            )
            if (topic.questionCount > 0) {
                Pill(
                    text = "${(topic.fraction * 100).toInt()}%",
                    container = if (topic.fraction >= 1f) {
                        DroidTheme.colors.goodContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    content = if (topic.fraction >= 1f) {
                        DroidTheme.colors.onGoodContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        Text(
            text = topic.title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
        )

        if (topic.questionCount > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressBar(
                    fraction = animatedProgress,
                    modifier = Modifier.fillMaxWidth(),
                    height = 8.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.learned_of,
                            topic.mastered,
                            topic.questionCount,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (topic.fraction >= 1f) {
                        Pill(
                            text = stringResource(R.string.topic_completed),
                            container = DroidTheme.colors.goodContainer,
                            content = DroidTheme.colors.onGoodContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesCard(notesRead: Boolean, onClick: () -> Unit) {
    DroidCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        padding = PaddingValues(16.dp),
        spacing = 10.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow(
                text = stringResource(R.string.study_notes),
                color = MaterialTheme.colorScheme.primary,
            )
            if (notesRead) {
                Pill(
                    text = stringResource(R.string.notes_read),
                    container = DroidTheme.colors.goodContainer,
                    content = DroidTheme.colors.onGoodContainer,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_book),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.read_notes),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.read_notes_detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuestionsSectionHeader(
    shownCount: Int,
    totalCount: Int,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.questions),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Pill(
                text = if (hasActiveFilters) "$shownCount / $totalCount" else totalCount.toString(),
                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                content = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (hasActiveFilters) {
            TextButton(
                onClick = onClearFilters,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.clear_filters),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun LevelFilter(selected: Level?, onSelect: (Level?) -> Unit) {
    val description = stringResource(R.string.filter_by_level)
    ChipRow(
        options = listOf<Level?>(null) + Level.entries,
        selected = selected,
        label = { stringResource(it?.label() ?: R.string.all_levels) },
        onSelect = onSelect,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

@Preview(showBackground = true)
@Composable
private fun TopicScreenPreview() {
    DroidReadyTheme {
        TopicScreen(
            state = TopicState(
                topic = TopicProgress(
                    id = "coroutines",
                    title = "Coroutines & Flow",
                    mastered = 3,
                    questionCount = 8,
                    notesRead = true,
                ),
                questions = listOf(
                    Question(
                        id = "q1",
                        topicId = "coroutines",
                        text = "What is the difference between launch and async in Kotlin coroutines?",
                        answer = "launch returns a Job, while async returns a Deferred.",
                        level = Level.Easy,
                        tracks = listOf("core", "concurrency"),
                    ),
                    Question(
                        id = "q2",
                        topicId = "coroutines",
                        text = "How does structured concurrency prevent coroutine leaks?",
                        answer = "Parent jobs wait for child coroutines to complete.",
                        level = Level.Medium,
                        tracks = listOf("concurrency"),
                    ),
                ),
                mastered = setOf("q1"),
                hasQuiz = true,
            ),
            onIntent = {},
        )
    }
}
