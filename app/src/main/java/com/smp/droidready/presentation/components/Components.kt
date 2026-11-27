package com.smp.droidready.presentation.components

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.SyncError
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.theme.CodeText
import com.smp.droidready.presentation.theme.DroidTheme
import com.smp.droidready.presentation.theme.JetBrainsMono
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smp.droidready.R

val CardShape = RoundedCornerShape(16.dp)
val LargeCardShape = RoundedCornerShape(20.dp)
private val ButtonShape = RoundedCornerShape(14.dp)

/** The design's white, thin-bordered card. */
@Composable
fun DroidCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: RoundedCornerShape = CardShape,
    border: BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    spacing: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val color = MaterialTheme.colorScheme.surfaceContainer
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(padding), Arrangement.spacedBy(spacing), content = content)
    }
    if (onClick == null) {
        Surface(modifier = modifier, shape = shape, color = color, border = border, content = body)
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            border = border,
            content = body,
        )
    }
}

@Composable
fun Pill(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .background(container, CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = content,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
fun LevelPill(level: Level, modifier: Modifier = Modifier) {
    val colors = DroidTheme.colors
    val (container, content) = when (level) {
        Level.Easy -> colors.goodContainer to colors.onGoodContainer
        Level.Medium -> colors.infoContainer to colors.onInfoContainer
        Level.Hard -> colors.warnContainer to colors.onWarnContainer
    }
    Pill(stringResource(level.label()), container, content, modifier)
}

fun Level.label(): Int = when (this) {
    Level.Easy -> R.string.easy
    Level.Medium -> R.string.medium
    Level.Hard -> R.string.hard
}

/** Small capitals label above a block, such as "ANSWER". */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = 0.8.sp,
    )
}

@Composable
fun ProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    track: Color = DroidTheme.colors.track,
    fill: Color = MaterialTheme.colorScheme.primary,
) {
    Box(modifier.height(height).clip(CircleShape).background(track)) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(fill, CircleShape)
        )
    }
}

@Composable
fun IconAction(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Icon(painterResource(icon), description)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    colors: Pair<Color, Color>? = null,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = ButtonShape,
        colors = if (colors == null) {
            ButtonDefaults.buttonColors(
                containerColor = DroidTheme.colors.button,
                contentColor = DroidTheme.colors.onButton,
            )
        } else {
            ButtonDefaults.buttonColors(containerColor = colors.first, contentColor = colors.second)
        },
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.padding(end = 8.dp).size(18.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = ButtonShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

/** A question in a list. [overline] names its topic where the list mixes topics. */
@Composable
fun QuestionCard(
    question: Question,
    onClick: () -> Unit,
    bookmarked: Boolean,
    onBookmarkChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    overline: String? = null,
    learned: Boolean = false,
    /** Marked "Still learning": shown with an orange dot, so what needs review stands out. */
    learning: Boolean = false,
    /** Marks the question showing beside this list. */
    chosen: Boolean = false,
) {
    DroidCard(
        modifier = modifier.fillMaxWidth().semantics { selected = chosen },
        onClick = onClick,
        border = if (chosen) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        // The bookmark button has its own space around its icon.
        padding = PaddingValues(start = 16.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
                if (overline != null) {
                    Text(
                        overline,
                        color = DroidTheme.colors.onGoodContainer,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                MarkdownText(question.text, style = MaterialTheme.typography.titleSmall)
                // Lists that mix topics stay compact, as in the design.
                if (overline == null) question.level?.let { LevelPill(it) }
            }
            if (learning && !learned) {
                val label = stringResource(R.string.still_learning)
                Box(
                    Modifier.size(28.dp).semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(12.dp).background(DroidTheme.colors.warn, CircleShape))
                }
            }
            if (learned) {
                Box(
                    Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        stringResource(R.string.learned),
                        Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            IconAction(
                if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                stringResource(
                    if (bookmarked) R.string.remove_bookmark else R.string.add_bookmark
                ),
                onClick = { onBookmarkChange(!bookmarked) },
            )
        }
    }
}

/** Shown until the first download succeeds. */
@Composable
fun EmptyContent(status: ContentStatus, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (status.busy) {
            LoadingPlaceholders()
        } else {
            Text(
                status.error?.message() ?: stringResource(R.string.no_content),
                textAlign = TextAlign.Center,
            )
            PrimaryButton(stringResource(R.string.retry), onRetry)
        }
    }
}

/**
 * Grey shapes where the cards will be, with a slim bar, while content downloads. They
 * don't pulse, so nothing moves for people who turned animations off.
 */
@Composable
fun LoadingPlaceholders(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val fill = DroidTheme.colors.track
    val label = stringResource(R.string.downloading)
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = fill)
        Box(Modifier.fillMaxWidth(0.6f).height(28.dp).background(fill, shape))
        Box(Modifier.fillMaxWidth().height(120.dp).background(fill, shape))
        repeat(3) { Box(Modifier.fillMaxWidth().height(72.dp).background(fill, shape)) }
        Text(
            label,
            Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

/** For a screen whose topic or question isn't there: still loading, or removed. */
@Composable
fun MissingContent(status: ContentStatus, onRetry: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        IconAction(R.drawable.ic_back, stringResource(R.string.back), onBack)
        EmptyContent(status, onRetry, Modifier.fillMaxSize())
    }
}

@Composable
fun SyncError.message(): String = stringResource(
    when (this) {
        SyncError.NoConnection -> R.string.error_no_connection
        SyncError.Unreachable -> R.string.error_unreachable
        SyncError.Server -> R.string.error_server
        SyncError.ContentMismatch -> R.string.error_mismatch
        SyncError.InvalidContent -> R.string.error_invalid
        SyncError.AppTooOld -> R.string.error_app_too_old
        SyncError.Storage -> R.string.error_storage
    }
)
