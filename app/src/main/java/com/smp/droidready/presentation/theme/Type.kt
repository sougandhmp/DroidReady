@file:OptIn(ExperimentalTextApi::class)

package com.smp.droidready.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.smp.droidready.R

// Variable fonts. Android 7 (API 24-25) ignores the weight setting and uses the default.
private fun family(resource: Int) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(resource, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    }
)

val Inter = family(R.font.inter)
val SpaceGrotesk = family(R.font.space_grotesk)
val JetBrainsMono = family(R.font.jetbrains_mono)

private fun heading(size: Int, lineHeight: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = tracking.sp,
    )

private fun body(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(
        fontFamily = Inter,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
    )

val Typography = Typography(
    displaySmall = heading(34, 38, FontWeight.Bold, -0.8),
    headlineLarge = heading(28, 33, FontWeight.Bold, -0.5),
    headlineMedium = heading(26, 32, FontWeight.Bold, -0.4),
    headlineSmall = heading(22, 29, FontWeight.Bold),
    titleLarge = heading(20, 26, FontWeight.SemiBold),
    titleMedium = heading(18, 24, FontWeight.SemiBold),
    titleSmall = body(15, 20, FontWeight.SemiBold),
    bodyLarge = body(16, 26),
    bodyMedium = body(15, 23),
    bodySmall = body(14, 20),
    labelLarge = body(14, 20, FontWeight.SemiBold),
    labelMedium = body(13, 18, FontWeight.SemiBold),
    labelSmall = body(12, 17, FontWeight.Medium),
)
