package com.smp.droidready.domain.usecase
import java.util.Calendar
import java.util.TimeZone

/** Calendar maths on days counted from 1 January 1970 in the local time zone. */
object StudyDays {
    private const val DAY_MS = 86_400_000L

    fun today(nowMillis: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Long =
        Math.floorDiv(nowMillis + zone.getOffset(nowMillis), DAY_MS)

    /** Consecutive study days up to today. A day not yet studied today doesn't break it. */
    fun streak(days: Set<Long>, today: Long): Int {
        var day = if (today in days) today else today - 1
        var count = 0
        while (day in days) {
            count++
            day--
        }
        return count
    }

    /** Milliseconds from [nowMillis] to the next [hour]:[minute] on the local clock. */
    fun millisUntil(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val next = Calendar.getInstance(zone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Adding a calendar day keeps the clock time across daylight saving changes.
        if (next.timeInMillis <= nowMillis) next.add(Calendar.DAY_OF_MONTH, 1)
        return next.timeInMillis - nowMillis
    }

    /** The seven days, Monday first, of the week containing [today]. */
    fun week(today: Long): List<Long> {
        // Day 0 was a Thursday, so shifting by 3 makes Monday zero.
        val monday = today - Math.floorMod(today + 3, 7L)
        return List(7) { monday + it }
    }
}
