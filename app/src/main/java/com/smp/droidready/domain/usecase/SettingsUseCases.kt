package com.smp.droidready.domain.usecase

import com.smp.droidready.domain.model.SpeechSettings
import kotlinx.coroutines.flow.first
import com.smp.droidready.domain.repository.BackgroundSync
import com.smp.droidready.domain.repository.ReminderScheduler
import javax.inject.Inject
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class ObserveSettingsUseCase @Inject constructor(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<Settings> = repository.settings
}

class SaveProfileUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(name: String, targetRole: String) {
        repository.setName(name.trim().take(MAX_NAME))
        repository.setTargetRole(targetRole.trim().take(MAX_ROLE))
    }

    companion object {
        const val MAX_NAME = 30
        const val MAX_ROLE = 40
    }
}

class SetInterviewDayUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(day: Long?) = repository.setInterviewDay(day)
}

class SetDailyReminderUseCase @Inject constructor(
    private val repository: SettingsRepository,
    private val reminders: ReminderScheduler,
) {
    suspend operator fun invoke(enabled: Boolean) {
        repository.setDailyReminder(enabled)
        if (enabled) reminders.schedule() else reminders.cancel()
    }
}

class SetWifiOnlyUseCase @Inject constructor(
    private val repository: SettingsRepository,
    private val backgroundSync: BackgroundSync,
) {
    suspend operator fun invoke(enabled: Boolean) {
        repository.setWifiOnly(enabled)
        backgroundSync.schedule(enabled)
    }
}

/** Brings scheduled work in line with the settings, for example after a restore. */
class ApplySchedulesUseCase @Inject constructor(
    private val repository: SettingsRepository,
    private val reminders: ReminderScheduler,
    private val backgroundSync: BackgroundSync,
) {
    suspend operator fun invoke() {
        val settings = repository.settings.first()
        backgroundSync.schedule(settings.wifiOnly)
        if (settings.dailyReminder) reminders.schedule() else reminders.cancel()
    }
}

class SetShowAllDetailsUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(enabled: Boolean) = repository.setShowAllDetails(enabled)
}

class UpdateSpeechUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(speech: SpeechSettings) = repository.setSpeech(speech)
}

class UpdateThemeUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(mode: ThemeMode) = repository.setThemeMode(mode)
}

class UpdateTextSizeUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(size: TextSize) = repository.setTextSize(size)
}

class CompleteOnboardingUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke() = repository.setOnboarded()
}
