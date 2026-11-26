package com.smp.droidready.presentation.question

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.Tracks
import com.smp.droidready.presentation.components.DroidCard
import com.smp.droidready.presentation.components.Eyebrow
import com.smp.droidready.presentation.components.LargeCardShape
import com.smp.droidready.presentation.components.MarkdownText
import com.smp.droidready.presentation.components.formatReviewDate
import com.smp.droidready.presentation.theme.DroidTheme

/** "Go deeper": why it's asked, the mistake, the follow-up and facts about the question. */
@Composable
fun DetailSections(state: QuestionState, question: Question, onIntent: (QuestionIntent) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val reviewed = question.reviewed?.let { formatReviewDate(it, locale) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Eyebrow(stringResource(R.string.go_deeper), Modifier.weight(1f).semantics { heading() })
        TextButton(onClick = { onIntent(QuestionIntent.ToggleAllDetails) }) {
            Text(stringResource(if (state.allOpen) R.string.collapse_all else R.string.expand_all))
        }
    }
    DroidCard(
        Modifier.fillMaxWidth(),
        shape = LargeCardShape,
        padding = PaddingValues(0.dp),
        spacing = 0.dp,
    ) {
        state.details.forEachIndexed { index, detail ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val open = detail in state.openDetails
            SectionHeader(detail, reviewed, open) { onIntent(QuestionIntent.ToggleDetail(detail)) }
            if (open) {
                SectionBody(detail, question, reviewed) { onIntent(QuestionIntent.ReportProblem) }
            }
        }
    }
}

@Composable
private fun SectionHeader(detail: Detail, reviewed: String?, open: Boolean, onToggle: () -> Unit) {
    val colors = DroidTheme.colors
    val (mark, badge, onBadge) = when (detail) {
        Detail.Why -> Triple("i", colors.goodContainer, colors.onGoodContainer)
        Detail.Mistake -> Triple("!", colors.warnContainer, colors.onWarnContainer)
        Detail.FollowUp -> Triple("?", colors.infoContainer, colors.onInfoContainer)
        Detail.About -> Triple("…", colors.neutralContainer, colors.onNeutralContainer)
    }
    val title = stringResource(
        when (detail) {
            Detail.Why -> R.string.why_they_ask
            Detail.Mistake -> R.string.common_mistake
            Detail.FollowUp -> R.string.likely_follow_up
            Detail.About -> R.string.about_question
        }
    )
    val peek = when (detail) {
        Detail.Why -> stringResource(R.string.peek_why)
        Detail.Mistake -> stringResource(R.string.peek_mistake)
        Detail.FollowUp -> stringResource(R.string.peek_follow_up)
        Detail.About -> reviewed?.let { stringResource(R.string.last_reviewed, it) }
            ?: stringResource(R.string.peek_about)
    }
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
                // Decoration: the title says which section this is.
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
            painterResource(R.drawable.ic_chevron), null,
            Modifier.rotate(if (open) -90f else 90f),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionBody(detail: Detail, question: Question, reviewed: String?, onReport: () -> Unit) {
    val colors = DroidTheme.colors
    val warning = detail == Detail.Mistake
    val background = if (warning) colors.warnContainer else MaterialTheme.colorScheme.background
    val content: Color = if (warning) colors.onWarnContainer else MaterialTheme.colorScheme.onSurface
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            .background(background, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val style = MaterialTheme.typography.bodyMedium
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (detail) {
                    Detail.Why -> MarkdownText(question.whyAsked.orEmpty(), style = style, color = content)
                    Detail.Mistake ->
                        MarkdownText(question.commonMistake.orEmpty(), style = style, color = content)
                    Detail.FollowUp -> {
                        MarkdownText(question.followUp.orEmpty(), style = style, color = content)
                        Text(stringResource(R.string.follow_up_hint), style = style, color = content)
                    }
                    Detail.About -> {
                        if (question.tracks.isNotEmpty()) {
                            val tracks = question.tracks.joinToString { Tracks.label(it) }
                            Text(stringResource(R.string.about_tracks, tracks), style = style)
                        }
                        reviewed?.let { Text(stringResource(R.string.last_reviewed, it), style = style) }
                        Text(stringResource(R.string.question_id, question.id), style = style)
                    }
                }
            }
        }
        if (detail == Detail.About) {
            TextButton(onClick = onReport, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.report_problem))
            }
        }
    }
}
