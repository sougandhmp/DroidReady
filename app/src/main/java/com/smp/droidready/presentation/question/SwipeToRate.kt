package com.smp.droidready.presentation.question

import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.smp.droidready.R
import com.smp.droidready.presentation.components.Pill
import com.smp.droidready.presentation.theme.DroidTheme

/** How far across the screen a drag must go to count, as a share of its width. */
private const val COMMIT_FRACTION = 0.3f

/** How far the card leans when dragged a full screen width. */
private const val TILT_DEGREES = 8f

/** A fast flick counts from half that distance. */
private val FLICK_VELOCITY = 800.dp

/**
 * Swipe right for "I know this", left for "Still learning". The buttons do the same, so
 * people who can't swipe, including TalkBack users, lose nothing.
 */
@Composable
fun SwipeToRate(
    questionId: String,
    onRate: (known: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth.toFloat()
        val flick = with(LocalDensity.current) { FLICK_VELOCITY.toPx() }
        val haptic = LocalHapticFeedback.current
        // Drag offsets follow the screen, but graphicsLayer does too, in either direction.
        val towardsKnown = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
        var offset by remember(questionId) { mutableFloatStateOf(0f) }
        // A tick as the drag reaches the distance that counts, so letting go is never a surprise.
        var pastThreshold by remember(questionId) { mutableStateOf(false) }
        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState {
                        offset += it
                        val past = kotlin.math.abs(offset) >= width * COMMIT_FRACTION
                        if (past && !pastThreshold) {
                            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        }
                        pastThreshold = past
                    },
                    onDragStopped = { velocity ->
                        val needed = width * COMMIT_FRACTION
                        val far = kotlin.math.abs(offset) >= needed
                        val flicked = kotlin.math.abs(offset) >= needed / 2 &&
                            kotlin.math.abs(velocity) >= flick && velocity * offset > 0
                        if (far || flicked) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            val known = offset * towardsKnown > 0
                            offset = 0f
                            pastThreshold = false
                            onRate(known)
                        } else {
                            offset = 0f
                            pastThreshold = false
                        }
                    },
                )
        ) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    translationX = offset
                    rotationZ = offset / width * TILT_DEGREES
                }
            ) { content() }
            SwipeLabel(offset * towardsKnown, width * COMMIT_FRACTION)
        }
    }
}

/** Names what letting go will do. It grows clearer as the drag gets there. */
@Composable
private fun BoxScope.SwipeLabel(offset: Float, needed: Float) {
    if (offset == 0f) return
    val known = offset > 0
    val colors = DroidTheme.colors
    Pill(
        stringResource(if (known) R.string.swipe_known else R.string.swipe_learning),
        if (known) MaterialTheme.colorScheme.primary else colors.warnContainer,
        if (known) MaterialTheme.colorScheme.onPrimary else colors.onWarnContainer,
        Modifier
            .align(if (known) Alignment.TopEnd else Alignment.TopStart)
            .padding(20.dp)
            .graphicsLayer { alpha = (kotlin.math.abs(offset) / needed).coerceAtMost(1f) },
    )
}
