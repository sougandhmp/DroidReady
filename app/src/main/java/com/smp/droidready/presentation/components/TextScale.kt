package com.smp.droidready.presentation.components

import com.smp.droidready.domain.model.TextSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Scales the text in [content], on top of the phone's own font size. */
@Composable
fun TextScale(size: TextSize, content: @Composable () -> Unit) {
    if (size == TextSize.Default) {
        // Leave the system's density alone, including Android 14's non-linear scaling.
        content()
        return
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * size.scale),
        content = content,
    )
}

/** True at text sizes where side-by-side boxes would split words, so layouts should stack. */
@Composable
fun hasVeryLargeText(): Boolean = LocalDensity.current.fontScale >= 1.5f

/**
 * Stops [content]'s text growing past [max] times its normal size. Only for fixed-width
 * labels beside an icon, such as the bottom bar, which would otherwise split words.
 */
@Composable
fun LimitedTextScale(max: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= max) {
        content()
        return
    }
    CompositionLocalProvider(LocalDensity provides Density(density.density, max), content = content)
}
