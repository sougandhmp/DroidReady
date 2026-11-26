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
    /** How study notes sound when read aloud. */
    val speech: SpeechSettings = SpeechSettings(),
)

enum class ThemeMode { System, Light, Dark }

/** How large study notes and answers are, relative to the phone's own font size. */
enum class TextSize(val scale: Float) {
    Small(0.9f),
    Default(1f),
    Large(1.15f),
    ExtraLarge(1.3f),
}

data class SpeechSettings(
    val speed: SpeechSpeed = SpeechSpeed.PhoneDefault,
    val pitch: SpeechPitch = SpeechPitch.PhoneDefault,
    val accent: SpeechAccent = SpeechAccent.American,
    /** Say where code samples are. Their code is never read out. */
    val announceCode: Boolean = true,
)

/** A null [rate] leaves the speed chosen in the phone's text-to-speech settings. */
enum class SpeechSpeed(val rate: Float?) {
    PhoneDefault(null),
    Slow(0.75f),
    Normal(1f),
    Fast(1.25f),
    Faster(1.5f),
}

/** A null [pitch] leaves the pitch chosen in the phone's text-to-speech settings. */
enum class SpeechPitch(val pitch: Float?) {
    PhoneDefault(null),
    Lower(0.8f),
    Higher(1.2f),
}

/** The study content is in English. [country] says which kind of English reads it. */
enum class SpeechAccent(val country: String) {
    American("US"),
    British("GB"),
    Indian("IN"),
    Australian("AU"),
}
