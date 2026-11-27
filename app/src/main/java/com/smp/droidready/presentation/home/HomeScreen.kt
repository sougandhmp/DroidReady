package com.smp.droidready.presentation.home

import androidx.compose.foundation.layout.safeDrawingPadding
import com.smp.droidready.presentation.components.SideMargins
import com.smp.droidready.presentation.components.CollectionWidth
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.border
import com.smp.droidready.presentation.components.hasVeryLargeText
import com.smp.droidready.presentation.components.PrimaryButton
import com.smp.droidready.presentation.theme.Ink
import com.smp.droidready.domain.model.SyncError
import com.smp.droidready.presentation.TopicProgress
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.EmptyContent
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.ProgressBar
import com.smp.droidready.presentation.components.message
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.theme.Mint
import com.smp.droidready.presentation.theme.NightMuted
import com.smp.droidready.presentation.theme.PaleMint
import com.smp.droidready.presentation.theme.White
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState,
    onIntent: (HomeIntent) -> Unit,
    /** Opens the questions to review. Plain navigation, so it doesn't go through the ViewModel. */
    onReview: () -> Unit = {},
) {
    val refresh = { onIntent(HomeIntent.Refresh) }
    if (state.topics.isEmpty()) {
        EmptyContent(state.status, refresh, Modifier.fillMaxSize())
        return
    }

    val veryLargeText = hasVeryLargeText()

    PullToRefreshBox(
        isRefreshing = state.status.syncing,
        onRefresh = refresh,
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
    ) {
        SideMargins(CollectionWidth) { side ->
        // Room for a third tile in each row on wide windows.
        val columns = when {
            veryLargeText -> 1
            maxWidth - side * 2 >= 600.dp -> 3
            else -> 2
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = side, end = side, top = 24.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.firstRun && state.firstQuestionId != null) {
                firstRun(state, refresh, onIntent)
                return@LazyColumn
            }
            item { Greeting(state.name, state.streak) }
            state.status.error?.let { item { OfflineNotice(it, refresh) } }
            state.continueTopic?.let { topic ->
                item {
                    ContinueCard(topic, state.started) {
                        onIntent(HomeIntent.TopicClicked(topic.id))
                    }
                }
            }
            if (state.hasQuiz) {
                item { DailyCard { onIntent(HomeIntent.DailyQuizClicked) } }
            }
            if (state.toReview > 0) {
                item { ReviewCard(state.toReview, onReview) }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.topics),
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = { onIntent(HomeIntent.SeeAllClicked) }) {
                        Text(stringResource(R.string.see_all))
                    }
                }
            }
            items(state.featuredTopics.chunked(columns), key = { row -> row.first().id }) { row ->
                Row(
                    Modifier.height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { topic ->
                        TopicTile(topic, Modifier.weight(1f).fillMaxHeight()) {
                            onIntent(HomeIntent.TopicClicked(topic.id))
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        }
    }
}

@Composable
private fun Greeting(name: String, streak: Int) {
    val greeting = stringResource(
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.good_morning
            in 12..16 -> R.string.good_afternoon
            else -> R.string.good_evening
        }
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(
                if (name.isBlank()) greeting else stringResource(R.string.greeting_name, greeting, name),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                stringResource(R.string.home_title),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        if (streak > 0) StreakPill(streak)
    }
}

@Composable
private fun StreakPill(streak: Int) {
    Row(
        Modifier
            .background(DroidTheme.colors.warnContainer, CircleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_flame), null, Modifier.size(16.dp),
            tint = DroidTheme.colors.onWarnContainer,
        )
        Text(
            pluralStringResource(R.plurals.days, streak, streak),
            color = DroidTheme.colors.onWarnContainer,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun OfflineNotice(error: SyncError, onRetry: () -> Unit) {
    DroidCard(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.showing_saved, error.message()),
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onRetry, contentPadding = PaddingValues(0.dp)) {
            Text(stringResource(R.string.retry))
        }
    }
}

@Composable
private fun ContinueCard(
    topic: TopicProgress,
    started: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = LargeCardShape,
        color = DroidTheme.colors.hero,
        contentColor = White,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(14.dp)) {
            Eyebrow(
                stringResource(if (started) R.string.continue_label else R.string.start_here),
                color = PaleMint,
            )
            Text(topic.title, style = MaterialTheme.typography.titleLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressBar(
                    topic.fraction,
                    Modifier.fillMaxWidth(),
                    track = DroidTheme.colors.heroTrack,
                    fill = Mint,
                )
                Row {
                    Text(
                        topicSummary(topic),
                        Modifier.weight(1f),
                        color = NightMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(if (started) R.string.resume else R.string.start),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/** Home before any progress: one place to begin, and three optional steps. */
private fun LazyListScope.firstRun(
    state: HomeState,
    onRetry: () -> Unit,
    onIntent: (HomeIntent) -> Unit,
) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.welcome_to_app),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                stringResource(R.string.lets_get_ready),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
    }
    state.status.error?.let { item { OfflineNotice(it, onRetry) } }
    state.continueTopic?.let { topic ->
        item { StartCard(topic) { onIntent(HomeIntent.StartFirstQuestionClicked) } }
    }
    item {
        Text(
            stringResource(R.string.make_it_yours),
            Modifier.padding(top = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
    }
    items(SetupStep.entries, key = { it.name }) { step ->
        SetupRow(step, done = step in state.setup) { onIntent(HomeIntent.SetupClicked) }
    }
    item {
        Text(
            stringResource(R.string.progress_appears),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun StartCard(topic: TopicProgress, onStart: () -> Unit) {
    Surface(
        shape = LargeCardShape,
        color = DroidTheme.colors.hero,
        contentColor = White,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(14.dp)) {
            Eyebrow(stringResource(R.string.start_here), color = PaleMint)
            Text(
                pluralStringResource(
                    R.plurals.start_topic, topic.questionCount, topic.title, topic.questionCount,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            PrimaryButton(
                stringResource(R.string.start_first_question),
                onStart,
                colors = Mint to Ink,
            )
        }
    }
}

@Composable
private fun SetupRow(step: SetupStep, done: Boolean, onClick: () -> Unit) {
    val (title, detail) = when (step) {
        SetupStep.InterviewDate -> R.string.setup_date to R.string.setup_date_detail
        SetupStep.Level -> R.string.setup_level to R.string.setup_level_detail
        SetupStep.Reminder -> R.string.setup_reminder to R.string.setup_reminder_detail
    }
    val state = stringResource(if (done) R.string.step_done else R.string.step_to_do)
    DroidCard(
        Modifier.fillMaxWidth().semantics { stateDescription = state },
        onClick = onClick,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val circle = if (done) {
                Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
            } else {
                Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
            }
            Box(Modifier.size(28.dp).then(circle), contentAlignment = Alignment.Center) {
                if (done) {
                    Icon(
                        painterResource(R.drawable.ic_check), null, Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun DailyCard(onClick: () -> Unit) {
    DroidCard(
        Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = LargeCardShape,
        padding = PaddingValues(16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(DroidTheme.colors.goodContainer, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_bolt), null, Modifier.size(22.dp),
                    tint = DroidTheme.colors.onGoodContainer,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.daily_five), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.daily_five_detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** How many questions wait in "Still learning", with a way to them. */
@Composable
private fun ReviewCard(count: Int, onClick: () -> Unit) {
    DroidCard(
        Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = LargeCardShape,
        padding = PaddingValues(16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(DroidTheme.colors.warnContainer, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_practice), null, Modifier.size(22.dp),
                    tint = DroidTheme.colors.onWarnContainer,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    pluralStringResource(R.plurals.to_review, count, count),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.to_review_detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TopicTile(topic: TopicProgress, modifier: Modifier, onClick: () -> Unit) {
    DroidCard(modifier.heightIn(min = 104.dp), onClick = onClick, padding = PaddingValues(14.dp)) {
        Text(topic.title, style = MaterialTheme.typography.titleSmall)
        Text(
            topicSummary(topic),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
        Spacer(Modifier.weight(1f))
        ProgressBar(topic.fraction, Modifier.fillMaxWidth(), height = 6.dp)
    }
}

@Composable
private fun topicSummary(topic: TopicProgress): String = when {
    topic.questionCount > 0 ->
        stringResource(R.string.learned_of, topic.mastered, topic.questionCount)
    topic.notesRead -> stringResource(R.string.notes_read)
    else -> stringResource(R.string.study_notes)
}
