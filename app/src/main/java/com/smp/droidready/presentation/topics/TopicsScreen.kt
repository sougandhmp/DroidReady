package com.smp.droidready.presentation.topics

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.smp.droidready.presentation.components.SideMargins
import com.smp.droidready.presentation.components.CollectionWidth
import com.smp.droidready.presentation.components.MinCardWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.presentation.TopicProgress
import com.smp.droidready.presentation.components.CardShape
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.EmptyContent
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.IconAction
import com.smp.droidready.presentation.components.ProgressBar
import com.smp.droidready.presentation.components.QuestionCard
import com.smp.droidready.presentation.theme.DroidTheme

@Composable
fun TopicsScreen(state: TopicsState, onIntent: (TopicsIntent) -> Unit) {
    if (state.topics.isEmpty()) {
        EmptyContent(state.status, { onIntent(TopicsIntent.Retry) }, Modifier.fillMaxSize())
        return
    }
    // The field keeps its own text: feeding it back through a flow can move the cursor.
    var query by rememberSaveable { mutableStateOf(state.query) }
    val update = { text: String ->
        query = text
        onIntent(TopicsIntent.QueryChanged(text))
    }
    val questions = state.matchingQuestions
    val notes = state.results.notes

    SideMargins(CollectionWidth, Modifier.safeDrawingPadding()) { side ->
    LazyVerticalGrid(
        GridCells.Adaptive(MinCardWidth),
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = side, end = side, top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.topics),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SearchField(query, update) }
        if (!state.searching) {
            items(state.topics, key = { it.id }) { topic ->
                TopicRow(topic) { onIntent(TopicsIntent.TopicClicked(topic.id)) }
            }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    pluralStringResource(R.plurals.questions_found, questions.size, questions.size),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            items(questions, key = { it.id }) {
                QuestionCard(
                    it,
                    onClick = { onIntent(TopicsIntent.QuestionClicked(it.id)) },
                    overline = state.topicTitles[it.topicId].orEmpty(),
                    bookmarked = it.id in state.bookmarks,
                    onBookmarkChange = { marked ->
                        onIntent(TopicsIntent.BookmarkChanged(it.id, marked))
                    },
                )
            }
            if (notes.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Eyebrow(stringResource(R.string.in_notes))
                }
                items(notes, key = { "note:${it.topicId}:${it.blockIndex}" }) { note ->
                    DroidCard(
                        Modifier.fillMaxWidth(),
                        onClick = { onIntent(TopicsIntent.NoteClicked(note)) },
                    ) {
                        Text(
                            listOf(note.topicTitle, note.heading)
                                .filter { it.isNotEmpty() }
                                .joinToString(" › "),
                            color = DroidTheme.colors.onGoodContainer,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(note.snippet, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp)) },
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            {
                IconAction(
                    R.drawable.ic_close,
                    stringResource(R.string.clear_search),
                    { onChange("") },
                )
            }
        },
        singleLine = true,
        shape = CardShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            // The field's edge must be visible enough to find it (WCAG 1.4.11).
            unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
    )
}

@Composable
private fun TopicRow(topic: TopicProgress, onClick: () -> Unit) {
    DroidCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        topic.title,
                        Modifier.weight(1f).alignByBaseline(),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        when {
                            topic.questionCount > 0 -> stringResource(
                                R.string.count_of, topic.mastered, topic.questionCount
                            )
                            topic.notesRead -> stringResource(R.string.notes_read)
                            else -> stringResource(R.string.study_notes)
                        },
                        Modifier.alignByBaseline(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                ProgressBar(topic.fraction, Modifier.fillMaxWidth(), height = 6.dp)
            }
            Icon(
                painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
