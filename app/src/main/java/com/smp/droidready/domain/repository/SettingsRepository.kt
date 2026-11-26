package com.smp.droidready.domain.repository

import com.smp.droidready.domain.model.SpeechSettings
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<Settings>

    suspend fun setName(name: String)

    suspend fun setTargetRole(role: String)

    suspend fun setInterviewDay(day: Long?)

    suspend fun setDailyReminder(enabled: Boolean)

    suspend fun setWifiOnly(enabled: Boolean)

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setTextSize(size: TextSize)

    suspend fun setShowAllDetails(enabled: Boolean)

    suspend fun setSpeech(speech: SpeechSettings)

    suspend fun setOnboarded()
}
