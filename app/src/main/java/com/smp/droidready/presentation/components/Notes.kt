package com.smp.droidready.presentation.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.presentation.theme.DroidTheme

/** What sets an answer apart from a web search: why it's asked, and where people slip. */
@Composable
fun InterviewNotes(whyAsked: String?, commonMistake: String?) {
    whyAsked?.let {
        Note(R.string.why_they_ask, it, DroidTheme.colors.onGoodContainer)
    }
    commonMistake?.let {
        Note(R.string.common_mistake, it, DroidTheme.colors.warnText)
    }
}

@Composable
private fun Note(title: Int, text: String, colour: Color) {
    DroidCard(Modifier.fillMaxWidth(), shape = LargeCardShape, spacing = 8.dp) {
        Eyebrow(stringResource(title), color = colour)
        SelectionContainer { MarkdownText(text, style = MaterialTheme.typography.bodyMedium) }
    }
}
