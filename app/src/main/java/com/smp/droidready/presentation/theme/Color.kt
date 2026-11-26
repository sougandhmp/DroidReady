package com.smp.droidready.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF14201A)
val InkSoft = Color(0xFF3D4A42)
val Muted = Color(0xFF55625A)
val Paper = Color(0xFFF5F6F1)
val White = Color(0xFFFFFFFF)
val Border = Color(0xFFE1E5DE)
val BorderStrong = Color(0xFFD3D9CF)
val Track = Color(0xFFE8ECE5)
val Green = Color(0xFF1F7A4D)
val GreenText = Color(0xFF1A6841)
val GreenTint = Color(0xFFE3F1E8)
val Mint = Color(0xFF5BC28A)
val PaleMint = Color(0xFFA9D8BC)
val NightSurface = Color(0xFF1E2D25)
val NightBorder = Color(0xFF2C3A32)
val NightMuted = Color(0xFFC9D3CD)
val CodeText = Color(0xFFE6ECE8)

/** Syntax colours. Code blocks are dark in both themes, so one set serves both. */
object SyntaxColors {
    val keyword = Color(0xFF7FD1A8)
    val type = Color(0xFF8EC5FF)
    val string = Color(0xFFF5C28B)
    val number = Color(0xFFD7AEFB)
    val annotation = Color(0xFFE5D77A)
    val comment = Color(0xFF8FA398)
}

/** Design colours that Material's colour scheme has no slot for. */
@Immutable
data class DroidColors(
    val hero: Color,
    val track: Color,
    /** The progress track on the [hero] card. */
    val heroTrack: Color,
    /** The selected half of a two-way switch. */
    val segmentSelected: Color,
    val switchOffTrack: Color,
    val switchOffThumb: Color,
    val inlineCodeBackground: Color,
    /** Unspecified keeps the colour of the surrounding text. */
    val inlineCodeText: Color,
    val chartBar: Color,
    val codeBackground: Color,
    val codeBorder: Color,
    val goodContainer: Color,
    val onGoodContainer: Color,
    val warnContainer: Color,
    val onWarnContainer: Color,
    val warn: Color,
    /** Warning colour for text on cards. */
    val warnText: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    /** The main action button. In the dark theme it is deeper than the accent text. */
    val button: Color,
    val onButton: Color,
)

val LightDroidColors = DroidColors(
    hero = Ink,
    track = Track,
    heroTrack = NightBorder,
    segmentSelected = White,
    // Darker than the design's #B9C2B4, which is too faint to see (1.8:1 on white).
    switchOffTrack = Color(0xFF87928A),
    switchOffThumb = White,
    inlineCodeBackground = Track,
    inlineCodeText = Color.Unspecified,
    chartBar = PaleMint,
    codeBackground = Ink,
    codeBorder = Color.Transparent,
    goodContainer = GreenTint,
    onGoodContainer = GreenText,
    warnContainer = Color(0xFFFCEBD9),
    onWarnContainer = Color(0xFF8A4200),
    warn = Color(0xFFB45309),
    warnText = Color(0xFF8A4200),
    infoContainer = Color(0xFFE5ECFD),
    onInfoContainer = Color(0xFF1D4ED8),
    neutralContainer = Track,
    onNeutralContainer = InkSoft,
    button = Green,
    onButton = White,
)

// Dark theme, from the design's dark screens.
val DarkGround = Color(0xFF0F1512)
val DarkCard = Color(0xFF18211C)
val DarkBorder = Color(0xFF26322B)
val DarkOutline = Color(0xFF34423A)
val DarkText = Color(0xFFE8EEEA)
val DarkTextSecondary = Color(0xFFA3B0A8)
val DarkAccent = Color(0xFF5BC28A)
val DarkAccentContainer = Color(0xFF1E3A2A)
val DarkOnAccentContainer = Color(0xFFA9D8BC)

val DarkDroidColors = DroidColors(
    hero = Color(0xFF22302A),
    track = DarkBorder,
    heroTrack = DarkOutline,
    segmentSelected = DarkOutline,
    switchOffTrack = Color(0xFF6E7A72),
    switchOffThumb = White,
    // Colour alone marks inline code; boxes behind it break up lines of text.
    inlineCodeBackground = Color.Transparent,
    inlineCodeText = Color(0xFFC4E3D2),
    chartBar = Color(0xFF3F7F5D),
    codeBackground = Color(0xFF22302A),
    codeBorder = DarkOutline,
    goodContainer = DarkAccentContainer,
    onGoodContainer = DarkOnAccentContainer,
    warnContainer = Color(0xFF3A2A18),
    onWarnContainer = Color(0xFFF5B98A),
    warn = Color(0xFFF09A4C),
    warnText = Color(0xFFF5B98A),
    infoContainer = Color(0xFF1B2A4A),
    onInfoContainer = Color(0xFFA9C1FF),
    neutralContainer = DarkBorder,
    onNeutralContainer = Color(0xFFC9D3CD),
    button = Green,
    onButton = White,
)

/** Marks on code lines that can be tapped. Code is dark in both themes. */
object CodeMarks {
    val lineNumber = Color(0xFFA6B2AA)
    val selected = Color(0xFF33443A)
    val selectedEdge = Color(0xFF5BC28A)
    val bug = Color(0xFF3A2A18)
    val bugEdge = Color(0xFFF5B98A)
}
