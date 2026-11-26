package com.smp.droidready.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal val LightColorScheme = lightColorScheme(
    primary = Green,
    onPrimary = White,
    primaryContainer = GreenTint,
    onPrimaryContainer = GreenText,
    secondaryContainer = GreenTint,
    onSecondaryContainer = Green,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = White,
    surfaceContainerLow = White,
    surfaceContainer = White,
    surfaceContainerHigh = White,
    surfaceContainerHighest = Track,
    outline = BorderStrong,
    outlineVariant = Border,
    // The Undo bar.
    inverseSurface = Ink,
    inverseOnSurface = White,
    inversePrimary = Mint,
)

internal val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = Color(0xFF08150E),
    primaryContainer = DarkAccentContainer,
    onPrimaryContainer = DarkOnAccentContainer,
    secondaryContainer = DarkAccentContainer,
    onSecondaryContainer = DarkOnAccentContainer,
    background = DarkGround,
    onBackground = DarkText,
    surface = DarkGround,
    onSurface = DarkText,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkCard,
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkCard,
    surfaceContainerHighest = DarkBorder,
    outline = DarkOutline,
    outlineVariant = DarkBorder,
    inverseSurface = DarkOutline,
    inverseOnSurface = White,
    inversePrimary = Color(0xFF7ED3A3),
)

private val LocalDroidColors = staticCompositionLocalOf { LightDroidColors }

object DroidTheme {
    val colors: DroidColors
        @Composable get() = LocalDroidColors.current
}

/** Uses the app's own palette rather than Android's dynamic colour, to match the designs. */
@Composable
fun DroidReadyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDroidColors provides if (darkTheme) DarkDroidColors else LightDroidColors
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            content = content,
        )
    }
}
