package com.smp.droidready.presentation

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.smp.droidready.presentation.theme.CodeMarks
import com.smp.droidready.presentation.theme.CodeText
import com.smp.droidready.presentation.theme.DarkColorScheme
import com.smp.droidready.presentation.theme.DarkDroidColors
import com.smp.droidready.presentation.theme.DroidColors
import com.smp.droidready.presentation.theme.Ink
import com.smp.droidready.presentation.theme.LightColorScheme
import com.smp.droidready.presentation.theme.LightDroidColors
import com.smp.droidready.presentation.theme.Mint
import com.smp.droidready.presentation.theme.NightBorder
import com.smp.droidready.presentation.theme.NightMuted
import com.smp.droidready.presentation.theme.NightSurface
import com.smp.droidready.presentation.theme.PaleMint
import com.smp.droidready.presentation.theme.SyntaxColors
import com.smp.droidready.presentation.theme.White
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks colour pairs against WCAG 2.1: 4.5:1 for text, and 3:1 for the parts of a control
 * needed to see it and its state. Add a pair here when a screen introduces one.
 */
class ContrastTest {
    private data class Pair(val name: String, val front: Color, val back: Color, val minimum: Double)

    private fun ratio(front: Color, back: Color): Double {
        val a = front.compositeOver(back).luminance() + 0.05
        val b = back.luminance() + 0.05
        return (maxOf(a, b) / minOf(a, b)).toDouble()
    }

    private fun text(name: String, front: Color, back: Color) = Pair(name, front, back, 4.5)

    private fun control(name: String, front: Color, back: Color) = Pair(name, front, back, 3.0)

    private fun pairs(scheme: ColorScheme, colors: DroidColors) = buildList {
        val ground = scheme.background
        val card = scheme.surfaceContainer
        for ((place, back) in listOf("ground" to ground, "card" to card)) {
            add(text("body on $place", scheme.onSurface, back))
            add(text("secondary on $place", scheme.onSurfaceVariant, back))
            add(text("accent on $place", scheme.primary, back))
            val inline = colors.inlineCodeBackground.compositeOver(back)
            val inlineText = colors.inlineCodeText.takeUnless { it == Color.Unspecified }
                ?: scheme.onSurface
            add(text("inline code on $place", inlineText, inline))
        }
        add(text("button label", colors.onButton, colors.button))
        add(text("on accent", scheme.onPrimary, scheme.primary))
        add(text("undo bar message", scheme.inverseOnSurface, scheme.inverseSurface))
        add(text("undo button", scheme.inversePrimary, scheme.inverseSurface))
        add(text("code on tapped line", CodeText, CodeMarks.selected))
        add(text("code on bug line", CodeText, CodeMarks.bug))
        add(text("line number", CodeMarks.lineNumber, colors.codeBackground))
        add(text("line number on tapped line", CodeMarks.lineNumber, CodeMarks.selected))
        add(control("tapped line bar", CodeMarks.selectedEdge, colors.codeBackground))
        add(control("bug line bar", CodeMarks.bugEdge, colors.codeBackground))
        add(text("selected chip", scheme.surface, scheme.onSurface))
        add(text("avatar and nav indicator", scheme.onPrimaryContainer, scheme.primaryContainer))
        add(text("correct pill", colors.onGoodContainer, colors.goodContainer))
        add(text("answer label on card", colors.onGoodContainer, card))
        add(text("info pill", colors.onInfoContainer, colors.infoContainer))
        add(text("warning pill", colors.onWarnContainer, colors.warnContainer))
        add(text("warning label on card", colors.warnText, card))
        add(text("neutral pill", colors.onNeutralContainer, colors.neutralContainer))
        add(text("selected segment", scheme.onSurface, colors.segmentSelected))
        add(text("hero title", White, colors.hero))
        add(text("hero detail", NightMuted, colors.hero))
        add(text("hero label", PaleMint, colors.hero))
        add(text("avatar initial", Mint, colors.hero))
        add(text("code", CodeText, colors.codeBackground))
        add(text("code keyword", SyntaxColors.keyword, colors.codeBackground))
        add(text("code type", SyntaxColors.type, colors.codeBackground))
        add(text("code string", SyntaxColors.string, colors.codeBackground))
        add(text("code number", SyntaxColors.number, colors.codeBackground))
        add(text("code annotation", SyntaxColors.annotation, colors.codeBackground))
        add(text("code comment", SyntaxColors.comment, colors.codeBackground))

        add(control("switch on", scheme.primary, card))
        add(control("switch on thumb", scheme.onPrimary, scheme.primary))
        add(control("switch off", colors.switchOffTrack, card))
        add(control("switch off thumb", colors.switchOffThumb, colors.switchOffTrack))
        add(control("progress on its track", scheme.primary, colors.track))
        add(control("progress on hero card", Mint, colors.heroTrack))
        add(control("search field edge", scheme.onSurfaceVariant, ground))
        add(control("chart bar for today", scheme.primary, card))
        add(text("resume banner", scheme.onSecondaryContainer, scheme.secondaryContainer))
        add(text("unselected theme segment", scheme.onSurface, colors.neutralContainer))
        add(text("read-aloud speed", White, colors.hero))
        add(control("play button icon", colors.hero, Mint))
        add(control("still learning dot", colors.warn, card))
        add(text("missed answer mark", colors.onWarnContainer, colors.warnContainer))
    }

    private fun failures(scheme: ColorScheme, colors: DroidColors) = pairs(scheme, colors)
        .filter { ratio(it.front, it.back) < it.minimum }
        .map { "%s: %.2f, needs %.1f".format(it.name, ratio(it.front, it.back), it.minimum) }

    @Test
    fun lightThemeMeetsContrast() =
        assertEquals(emptyList<String>(), failures(LightColorScheme, LightDroidColors))

    @Test
    fun darkThemeMeetsContrast() =
        assertEquals(emptyList<String>(), failures(DarkColorScheme, DarkDroidColors))

    @Test
    fun welcomeScreenMeetsContrast() = assertEquals(
        emptyList<String>(),
        listOf(
            text("title", White, Ink),
            text("body", NightMuted, Ink),
            text("button", Ink, Mint),
            text("sample question", White, NightSurface),
            text("sample pill", DarkDroidColors.onGoodContainer, NightBorder),
        ).filter { ratio(it.front, it.back) < it.minimum }.map { it.name },
    )
}
