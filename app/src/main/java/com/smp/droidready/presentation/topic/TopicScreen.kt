package com.smp.droidready.presentation.topic

import com.smp.droidready.presentation.components.ChipRow
import com.smp.droidready.presentation.components.TrackFilter
import com.smp.droidready.domain.model.Level
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.IconAction
import com.smp.droidready.presentation.components.MissingContent
import com.smp.droidready.presentation.components.ProgressBar
import com.smp.droidready.presentation.components.QuestionCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.presentation.components.label

@Composable
fun TopicScreen(state: TopicState, onIntent: (TopicIntent) -> Unit) {
    val topic = state.topic
    if (topic == null) {
        MissingContent(state.status, { onIntent(TopicIntent.Retry) }) {
            onIntent(TopicIntent.BackClicked)
        }
        return
    }
    val shown = state.shownQuestions
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction(R.drawable.ic_back, stringResource(R.string.back), {
                onIntent(TopicIntent.BackClicked)
            })
            if (state.hasQuiz) {
                TextButton(onClick = { onIntent(TopicIntent.PracticeClicked) }) {
                    Text(stringResource(R.string.practice_topic))
                }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        topic.title,
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    if (topic.questionCount > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProgressBar(topic.fraction, Modifier.weight(1f))
                            Text(
                                stringResource(
                                    R.string.learned_of, topic.mastered, topic.questionCount
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    NotesCard { onIntent(TopicIntent.NotesClicked) }
                    if (state.hasLevels) {
                        LevelFilter(state.filter) { onIntent(TopicIntent.FilterChanged(it)) }
                    }
                }
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        stringResource(
                            if (state.questions.isEmpty()) R.string.no_questions
                            else R.string.no_matching
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(shown, key = { it.id }) {
                QuestionCard(
                    it,
                    onClick = { onIntent(TopicIntent.QuestionClicked(it.id)) },
                    learned = it.id in state.mastered,
                )
            }
        }
    }
}

@Composable
private fun NotesCard(onClick: () -> Unit) {
    DroidCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_book), null, Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.read_notes), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.read_notes_detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun LevelFilter(selected: Level?, onSelect: (Level?) -> Unit) {
    ChipRow(
        options = listOf<Level?>(null) + Level.entries,
        selected = selected,
        label = { stringResource(it?.label() ?: R.string.all_levels) },
        onSelect = onSelect,
    )
}
