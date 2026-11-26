package com.smp.droidready.presentation.quiz

import androidx.compose.material3.TextButton
import com.smp.droidready.domain.model.QuizKind
import com.smp.droidready.presentation.components.Pill
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.Tracks
import com.smp.droidready.presentation.components.TrackFilter
import com.smp.droidready.presentation.components.CodeSurface
import com.smp.droidready.presentation.components.EmptyContent
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.IconAction
import com.smp.droidready.presentation.components.InterviewNotes
import com.smp.droidready.presentation.components.PrimaryButton
import com.smp.droidready.presentation.components.ReportSheet
import com.smp.droidready.presentation.components.SecondaryButton
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.theme.JetBrainsMono
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smp.droidready.R

/** A multiple-choice quiz. */
@Composable
fun QuizScreen(state: QuizState, onIntent: (QuizIntent) -> Unit) {
    val total = state.deck.size
    val close = { onIntent(QuizIntent.CloseClicked) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconAction(R.drawable.ic_close, stringResource(R.string.close_practice), close)
            if (state.index < total) {
                Segments(state.index, total, Modifier.weight(1f))
                Text(
                    "${state.index + 1}/$total",
                    Modifier.padding(horizontal = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        val question = state.question
        if (state.canFilter) {
            TrackFilter(
                tracks = state.tracks,
                selected = state.track,
                onSelect = { onIntent(QuizIntent.TrackChanged(it)) },
                modifier = Modifier.padding(start = 20.dp),
            )
        }
        when {
            state.finished -> Results(
                score = state.score,
                total = total,
                onAgain = { onIntent(QuizIntent.PracticeAgain) },
                onDone = close,
            )

            question != null -> {
                // The chips show the track until the first answer; after that the label does.
                val label = listOfNotNull(
                    state.topicTitles[question.topicId].orEmpty(),
                    state.track?.takeUnless { state.canFilter }?.let(Tracks::label),
                ).joinToString(" · ")
                QuizQuestionBody(
                    question = question,
                    label = if (state.isDaily) {
                        stringResource(R.string.daily_label, label)
                    } else {
                        label
                    },
                    picked = state.picked,
                    line = state.line,
                    correct = state.isCorrect,
                    onPick = { onIntent(QuizIntent.Pick(it)) },
                    onSelectLine = { onIntent(QuizIntent.SelectLine(it)) },
                    onReport = { onIntent(QuizIntent.ReportProblem) },
                    modifier = Modifier.weight(1f),
                )
                BottomBar(
                    answered = state.picked != null,
                    last = state.index == total - 1,
                    byLine = question.answeredByLine,
                    lineChosen = state.line != null,
                    onCheck = { onIntent(QuizIntent.CheckLine) },
                    onNext = { onIntent(QuizIntent.Next) },
                )
                if (state.reporting) {
                    ReportSheet(
                        question = question.question,
                        onDismiss = { onIntent(QuizIntent.ReportDismissed) },
                        onSubmit = { reason, details ->
                            onIntent(QuizIntent.ReportSubmitted(reason, details))
                        },
                    )
                }
            }

            state.status.busy || state.topicTitles.isEmpty() ->
                EmptyContent(state.status, { onIntent(QuizIntent.Retry) }, Modifier.fillMaxSize())

            else -> Text(stringResource(R.string.no_quiz), Modifier.padding(20.dp))
        }
    }
}

@Composable
private fun Segments(current: Int, total: Int, modifier: Modifier) {
    val description = stringResource(R.string.question_position, current + 1, total)
    Row(
        modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(total) {
            val color = when {
                it < current -> MaterialTheme.colorScheme.primary
                it == current -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.outline
            }
            Box(Modifier.weight(1f).height(6.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun QuizQuestionBody(
    question: QuizQuestion,
    label: String,
    picked: Int?,
    line: Int?,
    correct: Boolean,
    onPick: (Int) -> Unit,
    onSelectLine: (Int) -> Unit,
    onReport: () -> Unit,
    modifier: Modifier,
) {
    val scroll = remember(question.id) { ScrollState(0) }
    Column(
        modifier.verticalScroll(scroll).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Eyebrow(label)
        when (question.kind) {
            QuizKind.Output -> KindPill(R.string.kind_output)
            QuizKind.Bug -> KindPill(R.string.kind_bug)
            QuizKind.Concept -> Unit
        }
        Text(
            question.question,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (question.answeredByLine) {
            Text(
                stringResource(R.string.tap_the_line),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            BugLines(
                code = question.code.orEmpty(),
                selected = line,
                bugLines = if (picked == null) emptyList() else question.bugLines,
                enabled = picked == null,
                onSelect = onSelectLine,
            )
        } else {
            question.code?.let { CodeSurface(it) }
        }
        val options = if (question.answeredByLine) emptyList() else question.options
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
            options.forEachIndexed { index, option ->
                Option(
                    letter = ('A' + index).toString(),
                    text = option,
                    mark = when {
                        picked == null -> Mark.Idle
                        index == question.answer -> Mark.Right
                        index == picked -> Mark.Wrong
                        else -> Mark.Idle
                    },
                    selected = index == picked,
                    enabled = picked == null,
                    // Code-style options match the design's monospace answers.
                    monospace = question.code != null,
                    onClick = { onPick(index) },
                )
            }
        }
        if (picked != null) {
            val colors = DroidTheme.colors
            val feedback = if (question.answeredByLine) {
                val found = if (correct) picked else question.bugLines.first()
                stringResource(
                    if (correct) R.string.line_correct else R.string.line_wrong,
                    found,
                    question.explanation,
                )
            } else {
                stringResource(
                    if (correct) R.string.feedback_correct else R.string.feedback_wrong,
                    question.explanation,
                )
            }
            Text(
                feedback,
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (correct) colors.goodContainer else colors.warnContainer,
                        RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = if (correct) colors.onGoodContainer else colors.onWarnContainer,
                style = MaterialTheme.typography.bodyMedium,
            )
            // Only after answering: the common mistake can give the answer away.
            InterviewNotes(question.whyAsked, question.commonMistake)
        }
        TextButton(onClick = onReport) { Text(stringResource(R.string.report_problem)) }
    }
}

@Composable
private fun KindPill(text: Int) {
    Pill(
        stringResource(text),
        DroidTheme.colors.infoContainer,
        DroidTheme.colors.onInfoContainer,
    )
}

private enum class Mark { Idle, Right, Wrong }

@Composable
private fun Option(
    letter: String,
    text: String,
    mark: Mark,
    selected: Boolean,
    enabled: Boolean,
    monospace: Boolean,
    onClick: () -> Unit,
) {
    val colors = DroidTheme.colors
    val scheme = MaterialTheme.colorScheme
    val container = when (mark) {
        Mark.Idle -> scheme.surfaceContainer
        Mark.Right -> colors.goodContainer
        Mark.Wrong -> colors.warnContainer
    }
    val edge = when (mark) {
        Mark.Idle -> BorderStroke(1.dp, scheme.outline)
        Mark.Right -> BorderStroke(2.dp, scheme.primary)
        Mark.Wrong -> BorderStroke(2.dp, colors.warn)
    }
    val (badge, onBadge) = when (mark) {
        Mark.Idle -> colors.neutralContainer to colors.onNeutralContainer
        Mark.Right -> scheme.primary to scheme.onPrimary
        Mark.Wrong -> colors.warn to scheme.surface
    }
    val shape = RoundedCornerShape(14.dp)
    Surface(shape = shape, color = container, border = edge) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .selectable(selected, enabled, Role.RadioButton, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(28.dp).background(badge, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter, color = onBadge, style = MaterialTheme.typography.labelLarge)
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = if (monospace) JetBrainsMono else null,
            )
        }
    }
}

@Composable
private fun BottomBar(
    answered: Boolean,
    last: Boolean,
    byLine: Boolean,
    lineChosen: Boolean,
    onCheck: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 52.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (answered) {
                    PrimaryButton(
                        stringResource(if (last) R.string.see_results else R.string.next_question),
                        onNext,
                        Modifier.fillMaxWidth(),
                    )
                } else if (byLine) {
                    PrimaryButton(
                        stringResource(
                            if (lineChosen) R.string.check_answer else R.string.tap_line_first
                        ),
                        onCheck,
                        Modifier.fillMaxWidth(),
                        enabled = lineChosen,
                        colors = MaterialTheme.colorScheme.onSurface to
                            MaterialTheme.colorScheme.surface,
                    )
                } else {
                    Text(
                        stringResource(R.string.pick_answer),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun Results(score: Int, total: Int, onAgain: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$score/$total", style = MaterialTheme.typography.displaySmall)
        Text(stringResource(R.string.quiz_result), textAlign = TextAlign.Center)
        PrimaryButton(stringResource(R.string.practice_again), onAgain, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.done), onDone, Modifier.fillMaxWidth())
    }
}
