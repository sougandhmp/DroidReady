package com.smp.droidready.domain.model

data class Settings(
    val name: String = "",
    val themeMode: ThemeMode = ThemeMode.System,
    val textSize: TextSize = TextSize.Default,
    val onboarded: Boolean = false,
    /** The job the user is preparing for, in their own words. */
    val targetRole: String = "",
    /** The day of the interview, counted from 1 January 1970, or null if not set. */
    val interviewDay: Long? = null,
    val dailyReminder: Boolean = false,
    /** Only download new content on an unmetered network. */
    val wifiOnly: Boolean = false,
    /** Open why it's asked, the mistake and the follow-up as soon as an answer shows. */
    val showAllDetails: Boolean = false,
)

enum class ThemeMode { System, Light, Dark }

/** How large study notes and answers are, relative to the phone's own font size. */
enum class TextSize(val scale: Float) {
    Small(0.9f),
    Default(1f),
    Large(1.15f),
    ExtraLarge(1.3f),
}
