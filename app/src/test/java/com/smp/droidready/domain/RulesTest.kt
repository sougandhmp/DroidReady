package com.smp.droidready.domain

import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.usecase.ApplySchedulesUseCase
import com.smp.droidready.domain.usecase.StudyDays
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.WeakTopicsUseCase
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RulesTest {
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()

    @Test
    fun weakTopicsRankStillLearningFirstThenLeastLearned() {
        val content = StudyContent(
            questions = listOf("strong", "untouched", "struggling").flatMap { topic ->
                listOf(1, 2).map { Question("$topic$it", topic, "?", "a", null) }
            }
        )
        val progress = StudyProgress(
            mastered = setOf("strong1", "strong2", "struggling2"),
            learning = setOf("struggling1"),
        )
        assertEquals(
            listOf("struggling", "untouched", "strong"),
            WeakTopicsUseCase()(content, progress),
        )
    }

    @Test
    fun wifiOnlyHoldsBackOnlyAutomaticUpdatesOnMobileData() = runTest {
        val content = FakeContentRepository()
        val sync = SyncContentUseCase(content, settings, device, device)
        settings.settings.value = Settings(wifiOnly = true)
        device.metered = true

        assertEquals(SyncResult.WaitingForWifi, sync(requested = false))
        assertEquals(0, content.syncCount)
        sync(requested = true)
        assertEquals(1, content.syncCount)

        device.metered = false
        sync(requested = false)
        assertEquals(2, content.syncCount)
    }

    @Test
    fun wifiOnlyStillAllowsTheFirstDownload() = runTest {
        val content = FakeContentRepository(StudyContent())
        settings.settings.value = Settings(wifiOnly = true)
        device.metered = true
        SyncContentUseCase(content, settings, device, device)(requested = false)
        assertEquals(1, content.syncCount)
    }

    @Test
    fun savedSettingsAreAppliedAtLaunch() = runTest {
        settings.settings.value = Settings(dailyReminder = true, wifiOnly = true)
        ApplySchedulesUseCase(settings, device, device)()
        assertEquals(true, device.reminderOn)
        assertEquals(true, device.syncOnWifiOnly)
    }

    private fun hoursUntilReminder(zoneId: String, month: Int, day: Int, hour: Int, minute: Int): Double {
        val zone = TimeZone.getTimeZone(zoneId)
        val now = Calendar.getInstance(zone).apply {
            clear()
            set(2026, month, day, hour, minute)
        }.timeInMillis
        return StudyDays.millisUntil(19, 30, now, zone) / 3_600_000.0
    }

    @Test
    fun reminderIsLaterTodayOrTomorrow() {
        assertEquals(1.5, hoursUntilReminder("UTC", Calendar.MARCH, 1, 18, 0), 0.001)
        assertEquals(24.0, hoursUntilReminder("UTC", Calendar.MARCH, 1, 19, 30), 0.001)
        assertEquals(23.0, hoursUntilReminder("UTC", Calendar.MARCH, 1, 20, 30), 0.001)
    }

    @Test
    fun reminderKeepsItsClockTimeAcrossDaylightSaving() {
        // Sydney moves its clocks forward on 4 October 2026, so that night is an hour short.
        assertEquals(
            22.0,
            hoursUntilReminder("Australia/Sydney", Calendar.OCTOBER, 3, 20, 30),
            0.001,
        )
    }
}
