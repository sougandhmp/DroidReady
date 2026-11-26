package com.smp.droidready.presentation.quiz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smp.droidready.R
import com.smp.droidready.presentation.components.colouredLines
import com.smp.droidready.presentation.theme.CodeMarks
import com.smp.droidready.presentation.theme.CodeText
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.theme.JetBrainsMono

/**
 * Code whose lines can be chosen. Long lines scroll sideways. [bugLines] is empty until
 * the answer is checked, and then marks the right ones.
 */
@Composable
fun BugLines(
    code: String,
    selected: Int?,
    bugLines: List<Int>,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    val lines = remember(code) { code.lines() }
    val coloured = remember(code) { colouredLines(code, "kotlin") }
    val style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 19.sp)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = DroidTheme.colors.codeBackground,
        border = BorderStroke(1.dp, DroidTheme.colors.codeBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints {
            val width = maxWidth
            Column(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
                    // Every row is as wide as the longest line, and at least the box.
                    .width(IntrinsicSize.Max)
                    .widthIn(min = width)
                    .selectableGroup(),
            ) {
                lines.forEachIndexed { index, text ->
                    val number = index + 1
                    val chosen = number == selected
                    val bug = number in bugLines
                    val mark = when {
                        bug -> CodeMarks.bug
                        chosen -> CodeMarks.selected
                        else -> null
                    }
                    val edge = when {
                        bug -> CodeMarks.bugEdge
                        chosen -> CodeMarks.selectedEdge
                        else -> Color.Transparent
                    }
                    val description = stringResource(
                        if (bug) R.string.bug_line_description else R.string.line_description,
                        number,
                        text.trim(),
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(chosen, enabled, Role.RadioButton) { onSelect(number) }
                            .semantics { contentDescription = description }
                            .background(mark ?: Color.Transparent)
                            // A bar as well as a tint, so colour isn't the only sign.
                            .drawBehind { drawRect(edge, size = Size(4.dp.toPx(), size.height)) }
                            .heightIn(min = 36.dp)
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "$number",
                            Modifier.width(22.dp).clearAndSetSemantics {},
                            color = CodeMarks.lineNumber,
                            style = style,
                            textAlign = TextAlign.End,
                        )
                        Text(
                            coloured[index],
                            Modifier.clearAndSetSemantics {},
                            color = CodeText,
                            style = style,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
