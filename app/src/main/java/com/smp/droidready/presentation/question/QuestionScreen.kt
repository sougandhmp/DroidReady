package com.smp.droidready.presentation.question

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.key
import com.smp.droidready.presentation.components.centered
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.domain.model.Question
import com.smp.droidready.presentation.components.CodeSurface
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.IconAction
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.LevelPill
import com.smp.droidready.presentation.components.MarkdownText
import com.smp.droidready.presentation.components.MissingContent
import com.smp.droidready.presentation.components.PrimaryButton
import com.smp.droidready.presentation.components.ProgressBar
import com.smp.droidready.presentation.components.ReportSheet
import com.smp.droidready.presentation.components.SecondaryButton
import com.smp.droidready.presentation.components.TextScale
import com.smp.droidready.presentation.theme.DroidTheme
import kotlinx.coroutines.delay

private const val UNDO_MILLIS = 5_000L

/** One question. Rating it moves to the next one, with a moment to undo. */
@Composable
fun QuestionScreen(
    state: QuestionState,
    onIntent: (QuestionIntent) -> Unit,
    showBack: Boolean = true,
) {
    val question = state.question
    if (question == null) {
        MissingContent(state.status, { onIntent(QuestionIntent.Retry) }) {
            onIntent(QuestionIntent.BackClicked)
        }
        return
    }

    // Clipped, so a card being swiped doesn't cross into a list beside it.
    Column(Modifier.fillMaxSize().clipToBounds().safeDrawingPadding()) {
        Header(state, showBack, onIntent)
        Box(Modifier.weight(1f)) {
            SwipeToRate(
                questionId = question.id,
                onRate = { onIntent(QuestionIntent.Rate(it)) },
                modifier = Modifier.fillMaxSize(),
            ) { TextScale(state.textSize) { Body(state, question, onIntent) } }
            state.undo?.let {
                UndoBar(it, onIntent, Modifier.align(Alignment.BottomCenter))
            }
        }
        RatingBar(onIntent)
    }
    if (state.reporting) {
        ReportSheet(
            question = question.text,
            onDismiss = { onIntent(QuestionIntent.ReportDismissed) },
            onSubmit = { reason, details ->
                onIntent(QuestionIntent.ReportSubmitted(reason, details))
            },
        )
    }
}

@Composable
private fun Header(state: QuestionState, showBack: Boolean, onIntent: (QuestionIntent) -> Unit) {
    Row(
        Modifier.centered().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            IconAction(R.drawable.ic_back, stringResource(R.string.back), {
                onIntent(QuestionIntent.BackClicked)
            })
        } else {
            // Keeps the position centred.
            Spacer(Modifier.size(48.dp))
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(
                    R.string.position_in_topic, state.position, state.total, state.topicTitle,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The text above says the same, so screen readers skip the bar.
            ProgressBar(
                state.position.toFloat() / state.total.coerceAtLeast(1),
                Modifier.width(120.dp).clearAndSetSemantics {},
                height = 4.dp,
            )
        }
        IconAction(
            if (state.bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            stringResource(
                if (state.bookmarked) R.string.remove_bookmark else R.string.add_bookmark
            ),
            onClick = { onIntent(QuestionIntent.ToggleBookmark) },
        )
    }
}

@Composable
private fun Body(state: QuestionState, question: Question, onIntent: (QuestionIntent) -> Unit) {
    // A new scroll position for each question, kept when the window changes.
    val scroll = key(question.id) { rememberScrollState() }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            // The whole width is filled, so nothing shows through while a card is swiped.
            .background(MaterialTheme.colorScheme.background)
            .centered()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        question.level?.let { LevelPill(it) }
        MarkdownText(
            question.text,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (state.revealed) {
            DroidCard(Modifier.fillMaxWidth(), shape = LargeCardShape, spacing = 12.dp) {
                Eyebrow(
                    stringResource(R.string.answer),
                    Modifier.padding(top = 4.dp),
                    color = DroidTheme.colors.onGoodContainer,
                )
                SelectionContainer {
                    MarkdownText(question.answer, Modifier.padding(bottom = 4.dp))
                }
                question.code?.let { CodeSurface(it, Modifier.padding(bottom = 4.dp)) }
            }
            DetailSections(state, question, onIntent)
        } else {
            HiddenAnswer { onIntent(QuestionIntent.Reveal) }
        }
    }
}

@Composable
private fun HiddenAnswer(onReveal: () -> Unit) {
    val edge = MaterialTheme.colorScheme.outline
    val fill = MaterialTheme.colorScheme.surfaceContainer
    Column(
        Modifier
            .fillMaxWidth()
            .background(fill, LargeCardShape)
            .drawBehind {
                drawRoundRect(
                    color = edge,
                    cornerRadius = CornerRadius(20.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 4.dp.toPx())
                        ),
                    ),
                )
            }
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.say_aloud),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        PrimaryButton(
            stringResource(R.string.show_answer),
            onReveal,
            colors = MaterialTheme.colorScheme.onSurface to MaterialTheme.colorScheme.surface,
        )
    }
    Text(
        stringResource(R.string.details_after_answer),
        Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
    )
}

/** Shows what was just recorded. It stays longer for people who need more time. */
@Composable
private fun UndoBar(undo: RatingUndo, onIntent: (QuestionIntent) -> Unit, modifier: Modifier) {
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(undo) {
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            UNDO_MILLIS, containsText = true, containsControls = true,
        ) ?: UNDO_MILLIS
        delay(timeout)
        onIntent(QuestionIntent.UndoExpired)
    }
    Surface(
        modifier.centered().padding(horizontal = 20.dp, vertical = 12.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(
                    if (undo.mastered) R.string.marked_known else R.string.marked_learning
                ),
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { onIntent(QuestionIntent.UndoRating) }) {
                Text(
                    stringResource(R.string.undo),
                    color = MaterialTheme.colorScheme.inversePrimary,
                )
            }
        }
    }
}

@Composable
private fun RatingBar(onIntent: (QuestionIntent) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(R.string.swipe_hint),
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
            Row(
                Modifier.centered().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SecondaryButton(
                    stringResource(R.string.still_learning),
                    { onIntent(QuestionIntent.Rate(false)) },
                    Modifier.weight(1f),
                )
                PrimaryButton(
                    stringResource(R.string.i_know_this),
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onIntent(QuestionIntent.Rate(true))
                    },
                    Modifier.weight(1f),
                    icon = R.drawable.ic_check,
                )
            }
        }
    }
}
