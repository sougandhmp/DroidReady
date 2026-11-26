package com.smp.droidready.data.repository

import com.smp.droidready.domain.model.SpeechSettings
import javax.inject.Inject
import javax.inject.Singleton
import com.smp.droidready.data.preferences.PreferencesStore
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

@Singleton
class SettingsRepositoryImpl @Inject constructor(private val preferences: PreferencesStore) : SettingsRepository {
    override val settings: Flow<Settings> = preferences.settings

    override suspend fun setName(name: String) = preferences.setName(name)

    override suspend fun setTargetRole(role: String) = preferences.setTargetRole(role)

    override suspend fun setInterviewDay(day: Long?) = preferences.setInterviewDay(day)

    override suspend fun setDailyReminder(enabled: Boolean) = preferences.setDailyReminder(enabled)

    override suspend fun setWifiOnly(enabled: Boolean) = preferences.setWifiOnly(enabled)

    override suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

    override suspend fun setTextSize(size: TextSize) = preferences.setTextSize(size)

    override suspend fun setShowAllDetails(enabled: Boolean) = preferences.setShowAllDetails(enabled)

    override suspend fun setSpeech(speech: SpeechSettings) = preferences.setSpeech(speech)

    override suspend fun setOnboarded() = preferences.setOnboarded()
}
