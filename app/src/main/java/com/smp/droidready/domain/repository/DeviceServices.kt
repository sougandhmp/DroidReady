package com.smp.droidready.domain.repository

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
