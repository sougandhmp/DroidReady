package com.smp.droidready.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import com.smp.droidready.R
import com.smp.droidready.domain.model.TextSize
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val DAY_MS = 86_400_000L

/** A day number as, for example, "Fri 5 Dec" in the phone's language. */
@Composable
fun formatDay(day: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = SimpleDateFormat("EEE d MMM", locale)
    // Day numbers have no time zone, so formatting must not shift them.
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(day * DAY_MS))
}

fun TextSize.label(): Int = when (this) {
    TextSize.Small -> R.string.size_small
    TextSize.Default -> R.string.size_default
    TextSize.Large -> R.string.size_large
    TextSize.ExtraLarge -> R.string.size_extra_large
}

/** "2026-11-27" as "27 Nov 2026", or null if it isn't a date. */
fun formatReviewDate(isoDay: String, locale: Locale): String? {
    val utc = TimeZone.getTimeZone("UTC")
    val parsed = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = utc
            isLenient = false
        }.parse(isoDay)
    } catch (_: ParseException) {
        null
    } ?: return null
    return SimpleDateFormat("d MMM yyyy", locale).apply { timeZone = utc }.format(parsed)
}
