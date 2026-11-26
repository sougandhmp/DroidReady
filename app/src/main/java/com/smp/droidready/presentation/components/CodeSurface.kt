package com.smp.droidready.presentation.components

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smp.droidready.R
import com.smp.droidready.core.code.SyntaxHighlighter
import com.smp.droidready.core.code.TokenType
import com.smp.droidready.presentation.theme.CodeText
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.theme.JetBrainsMono
import com.smp.droidready.presentation.theme.SyntaxColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CODE_SIZE = 13
private const val HANGING_CHARS = 4
private const val COPIED_MS = 2_000L
private val CodeShape = RoundedCornerShape(14.dp)

/**
 * A code sample with syntax colours. Long lines scroll sideways; the reader can switch to
 * wrapping instead. Text diagrams never wrap, because their columns must line up.
 */
@Composable
fun CodeSurface(
    code: String,
    modifier: Modifier = Modifier,
    language: String = "kotlin",
    showActions: Boolean = true,
) {
    val canWrap = language != "text"
    var wrap by rememberSaveable(code) { mutableStateOf(false) }
    val lines = remember(code, language) { colouredLines(code, language) }
    val style = TextStyle(
        fontFamily = JetBrainsMono,
        fontSize = CODE_SIZE.sp,
        lineHeight = 20.sp,
        // Show operators such as -> and != as typed, not as joined glyphs.
        fontFeatureSettings = "liga 0, calt 0",
        color = CodeText,
    )
    Column(
        modifier
            .fillMaxWidth()
            .background(DroidTheme.colors.codeBackground, CodeShape)
            .border(1.dp, DroidTheme.colors.codeBorder, CodeShape)
    ) {
        if (showActions) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    language.ifBlank { "code" },
                    color = SyntaxColors.comment,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.weight(1f))
                if (canWrap) WrapButton(wrap) { wrap = !wrap }
                CopyButton(code)
            }
        }
        SelectionContainer {
            val padding = Modifier.padding(
                start = 12.dp, end = 12.dp, bottom = 14.dp,
                top = if (showActions) 0.dp else 14.dp,
            )
            if (wrap && canWrap) {
                // One Text per line, so wrapped text can be indented past its line's start.
                Column(padding.fillMaxWidth()) {
                    lines.forEach { line ->
                        val indent = line.text.takeWhile { it == ' ' }.length
                        // A monospace character is 0.6 of the font size wide.
                        val hanging = (indent + HANGING_CHARS) * CODE_SIZE * 0.6f
                        Text(
                            // An empty Text has no height, which would drop blank lines.
                            if (line.text.isEmpty()) AnnotatedString(" ") else line,
                            style = style.copy(textIndent = TextIndent(restLine = hanging.sp)),
                        )
                    }
                }
            } else {
                Column(Modifier.horizontalScroll(rememberScrollState()).then(padding)) {
                    Text(
                        buildAnnotatedString {
                            lines.forEachIndexed { i, line ->
                                if (i > 0) append('\n')
                                append(line)
                            }
                        },
                        softWrap = false,
                        style = style,
                    )
                }
            }
        }
    }
}

@Composable
private fun WrapButton(wrap: Boolean, onToggle: () -> Unit) {
    val state = stringResource(if (wrap) R.string.on else R.string.off)
    TextButton(
        onClick = onToggle,
        modifier = Modifier.semantics {
            role = Role.Switch
            stateDescription = state
        },
    ) {
        Text(
            stringResource(if (wrap) R.string.wrap_on else R.string.wrap),
            color = CodeText,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun CopyButton(code: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_MS)
            copied = false
        }
    }
    val label = stringResource(R.string.copy_code)
    TextButton(
        onClick = {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("code", code)))
                copied = true
            }
        },
    ) {
        Text(
            if (copied) stringResource(R.string.copied) else label,
            color = SyntaxColors.keyword,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** The code split into lines, each carrying its colours. */
internal fun colouredLines(code: String, language: String): List<AnnotatedString> {
    val all = buildAnnotatedString {
        append(code)
        SyntaxHighlighter.highlight(code, language).forEach {
            val colour = when (it.type) {
                TokenType.Keyword -> SyntaxColors.keyword
                TokenType.Type -> SyntaxColors.type
                TokenType.Text -> SyntaxColors.string
                TokenType.Comment -> SyntaxColors.comment
                TokenType.Number -> SyntaxColors.number
                TokenType.Annotation -> SyntaxColors.annotation
            }
            addStyle(SpanStyle(color = colour), it.start, it.end)
        }
    }
    var start = 0
    return code.split("\n").map { line ->
        all.subSequence(start, start + line.length).also { start += line.length + 1 }
    }
}
