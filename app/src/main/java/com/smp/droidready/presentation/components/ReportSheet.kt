package com.smp.droidready.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.core.markdown.InlineParser
import com.smp.droidready.presentation.ProblemReport
import com.smp.droidready.presentation.ReportReason
import com.smp.droidready.presentation.theme.DroidTheme

/** Asks what is wrong with a question before opening the GitHub issue. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(
    question: String,
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String) -> Unit,
) {
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var details by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.report_problem),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                "“${InlineParser.plainText(question)}”",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Column(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
                ReportReason.entries.forEach {
                    ReasonRow(stringResource(it.text()), reason == it) { reason = it }
                }
            }
            OutlinedTextField(
                value = details,
                onValueChange = { details = it.take(ProblemReport.MAX_DETAILS) },
                label = { Text(stringResource(R.string.report_details)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                shape = RoundedCornerShape(14.dp),
            )
            PrimaryButton(
                stringResource(R.string.continue_on_github),
                onClick = { reason?.let { onSubmit(it, details) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = reason != null,
                colors = MaterialTheme.colorScheme.onSurface to MaterialTheme.colorScheme.surface,
            )
            Text(
                stringResource(R.string.report_notice),
                Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ReasonRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) DroidTheme.colors.goodContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .selectable(selected, role = Role.RadioButton, onClick = onSelect)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected, onClick = null)
            Text(
                label,
                color = if (selected) DroidTheme.colors.onGoodContainer
                else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun ReportReason.text(): Int = when (this) {
    ReportReason.Wrong -> R.string.reason_wrong
    ReportReason.Outdated -> R.string.reason_outdated
    ReportReason.Unclear -> R.string.reason_unclear
    ReportReason.Code -> R.string.reason_code
}
