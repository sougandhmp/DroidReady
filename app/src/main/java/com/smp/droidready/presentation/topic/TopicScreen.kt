package com.smp.droidready.presentation.topic

import androidx.compose.foundation.layout.Spacer
import com.smp.droidready.domain.model.Tracks
import com.smp.droidready.presentation.components.SecondaryButton
import com.smp.droidready.presentation.components.PrimaryButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
    var showFilters by rememberSaveable { mutableStateOf(false) }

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
                    FilterSummary(state, onOpen = { showFilters = true }, onIntent = onIntent)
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
                            onAction = { onIntent(TopicIntent.FiltersCleared) },
                        )
                    }
                }
            }

            items(shown, key = { it.id }) { question ->
                QuestionCard(
                    question = question,
                    onClick = { onIntent(TopicIntent.QuestionClicked(question.id)) },
                    learned = question.id in state.mastered,
                    learning = question.id in state.learning,
                    chosen = question.id == chosenQuestion,
                    bookmarked = question.id in state.bookmarks,
                    onBookmarkChange = { onIntent(TopicIntent.BookmarkChanged(question.id, it)) },
                )
            }
        }
        }
    }
    if (showFilters) {
        FilterSheet(state, onIntent, onDismiss = { showFilters = false })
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

/**
 * "9 of 14 questions", a Filters button that says how many are on, and a removable chip
 * for each one. The choices themselves are in [FilterSheet], so the list keeps its room.
 */
@Composable
private fun FilterSummary(state: TopicState, onOpen: () -> Unit, onIntent: (TopicIntent) -> Unit) {
    val hasFilters = state.tracks.isNotEmpty() || state.hasLevels
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.questions),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.shown_of_total, state.shownQuestions.size, state.questions.size),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (hasFilters) {
                val active = state.activeFilters
                val description = if (active == 0) stringResource(R.string.filters)
                else pluralStringResource(R.plurals.filters_on, active, active)
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                ) {
                    Icon(painterResource(R.drawable.ic_filter), null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.filters), color = MaterialTheme.colorScheme.onSurface)
                    if (active > 0) {
                        Spacer(Modifier.size(8.dp))
                        Box(
                            Modifier.heightIn(min = 20.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                active.toString(),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
        if (state.activeFilters > 0) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                state.track?.let { track ->
                    ActiveFilterChip(Tracks.label(track)) { onIntent(TopicIntent.TrackChanged(null)) }
                }
                Level.entries.filter { it in state.levels }.forEach { level ->
                    ActiveFilterChip(stringResource(level.label())) { onIntent(TopicIntent.LevelToggled(level)) }
                }
                TextButton(onClick = { onIntent(TopicIntent.FiltersCleared) }, Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.clear_all))
                }
            }
        }
    }
}

@Composable
private fun ActiveFilterChip(label: String, onRemove: () -> Unit) {
    val description = stringResource(R.string.remove_filter, label)
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_close), null, Modifier.size(16.dp)) },
        shape = CircleShape,
        colors = InputChipDefaults.inputChipColors(
            selectedContainerColor = DroidTheme.colors.goodContainer,
            selectedLabelColor = DroidTheme.colors.onGoodContainer,
            selectedTrailingIconColor = DroidTheme.colors.onGoodContainer,
        ),
        border = null,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
    )
}

/**
 * The track as one choice and the levels as any number, each with how many questions it
 * would show, so a tap never empties the list by surprise. Levels with none are disabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(state: TopicState, onIntent: (TopicIntent) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.filter_questions),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            if (state.tracks.isNotEmpty()) {
                Eyebrow(stringResource(R.string.track))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.selectableGroup()) {
                        val options = listOf<String?>(null) + state.tracks
                        options.forEachIndexed { index, track ->
                            val on = track == state.track
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .selectable(on, role = Role.RadioButton) { onIntent(TopicIntent.TrackChanged(track)) }
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = on, onClick = null)
                                Text(
                                    if (track == null) stringResource(R.string.all_tracks) else Tracks.label(track),
                                    Modifier.weight(1f).padding(horizontal = 12.dp),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    state.countForTrack(track).toString(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (index < options.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
            if (state.hasLevels) {
                Eyebrow(stringResource(R.string.level_pick_any))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Level.entries.forEach { level ->
                        val on = level in state.levels
                        val count = state.countForLevel(level)
                        val enabled = on || count > 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (on) DroidTheme.colors.goodContainer else MaterialTheme.colorScheme.surface,
                            contentColor = when {
                                on -> DroidTheme.colors.onGoodContainer
                                enabled -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            border = BorderStroke(
                                if (on) 2.dp else 1.dp,
                                if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                Modifier
                                    .toggleable(on, enabled = enabled, role = Role.Checkbox) {
                                        onIntent(TopicIntent.LevelToggled(level))
                                    }
                                    .heightIn(min = 64.dp)
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (on) {
                                        Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                    }
                                    Text(stringResource(level.label()), style = MaterialTheme.typography.labelLarge)
                                }
                                Text(
                                    pluralStringResource(R.plurals.question_count, count, count),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
            val shown = state.shownQuestions.size
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                SecondaryButton(
                    stringResource(R.string.clear_all),
                    { onIntent(TopicIntent.FiltersCleared) },
                    Modifier.weight(1f),
                )
                PrimaryButton(
                    if (shown == 0) stringResource(R.string.no_questions_match)
                    else pluralStringResource(R.plurals.show_questions, shown, shown),
                    onDismiss,
                    Modifier.weight(2f),
                )
            }
        }
    }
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
