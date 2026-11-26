package com.smp.droidready.domain.repository

import com.smp.droidready.domain.model.SpeechSettings
import kotlinx.coroutines.flow.StateFlow

/** What the domain needs from the phone. The data layer implements these. */
interface NetworkMonitor {
    /** True on mobile data or another connection the user may pay for. */
    fun isMetered(): Boolean
}

interface ReminderScheduler {
    /** Schedules the next daily reminder. Safe to call when one is already scheduled. */
    fun schedule()

    fun cancel()
}

interface WidgetUpdater {
    /** Redraws home screen widgets after the content changes. */
    fun refresh()
}

interface BackgroundSync {
    fun schedule(wifiOnly: Boolean)
}

/** Reads text aloud with the phone's text-to-speech. Each screen that uses it has its own. */
interface Narrator {
    val narration: StateFlow<Narration>

    /** Reads [passages] in order in the [voice], stopping anything it was already reading. */
    fun read(passages: List<Passage>, voice: SpeechSettings)

    fun stop()

    /** Frees the speech engine, when the screen is gone for good. */
    fun release()
}

/** A stretch of text, such as a paragraph. [id] says which one is being read. */
data class Passage(val id: Int, val text: String)

sealed interface Narration {
    data object Idle : Narration

    /** [passageId] is null while the engine is getting ready. */
    data class Reading(val passageId: Int? = null) : Narration

    /** The phone has no speech engine that can read English. */
    data object Unavailable : Narration
}
