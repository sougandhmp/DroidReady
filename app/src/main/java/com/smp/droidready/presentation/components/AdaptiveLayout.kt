package com.smp.droidready.presentation.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/** The widest that text meant for reading gets, so lines stay easy to follow on tablets. */
val ReadingWidth = 720.dp

/** The widest that grids of cards get. */
val CollectionWidth = 1040.dp

/** The narrowest card in a grid. A window with room for two shows two columns. */
val MinCardWidth = 320.dp

/** The space at the sides of a screen on a phone. */
private val ScreenMargin = 20.dp

/**
 * Centres a block no wider than [max]. Put it after a scroll modifier, so that the empty
 * space at the sides still scrolls.
 */
fun Modifier.centered(max: Dp = ReadingWidth): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()

/**
 * For lazy lists, which keep the full width so that all of it scrolls. [side] is the
 * content padding at each side that keeps the items no wider than [max].
 */
@Composable
fun SideMargins(
    max: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.(side: Dp) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        content(max(ScreenMargin, (maxWidth - max) / 2))
    }
}
