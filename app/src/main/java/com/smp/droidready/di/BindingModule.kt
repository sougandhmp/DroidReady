package com.smp.droidready.di

import com.smp.droidready.data.device.AndroidNarrator
import com.smp.droidready.domain.repository.Narrator
import com.smp.droidready.domain.repository.WidgetUpdater
import com.smp.droidready.presentation.widget.AppWidgetUpdater
import com.smp.droidready.data.local.ContentLocalDataSource
import com.smp.droidready.data.local.FileLegacyContentCache
import com.smp.droidready.data.local.LegacyContentCache
import com.smp.droidready.data.local.RoomContentDataSource
import com.smp.droidready.data.preferences.ContentVersionStore
import com.smp.droidready.data.preferences.PreferencesStore
import com.smp.droidready.data.remote.ContentRemoteDataSource
import com.smp.droidready.data.remote.RetrofitContentDataSource
import com.smp.droidready.data.repository.ContentRepositoryImpl
import com.smp.droidready.data.repository.SettingsRepositoryImpl
import com.smp.droidready.data.repository.StudyRepositoryImpl
import com.smp.droidready.domain.repository.ContentRepository
import com.smp.droidready.domain.repository.SettingsRepository
import com.smp.droidready.domain.repository.StudyRepository
import com.smp.droidready.data.device.AndroidNetworkMonitor
import com.smp.droidready.data.reminder.WorkManagerReminderScheduler
import com.smp.droidready.data.sync.WorkManagerBackgroundSync
import com.smp.droidready.domain.repository.NetworkMonitor
import com.smp.droidready.domain.repository.ReminderScheduler
import com.smp.droidready.domain.repository.BackgroundSync
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Says which implementation stands behind each interface. */
@Module
@InstallIn(SingletonComponent::class)
interface BindingModule {
    @Binds
    fun contentRepository(impl: ContentRepositoryImpl): ContentRepository

    @Binds
    fun studyRepository(impl: StudyRepositoryImpl): StudyRepository

    @Binds
    fun settingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    fun remoteDataSource(impl: RetrofitContentDataSource): ContentRemoteDataSource

    @Binds
    fun localDataSource(impl: RoomContentDataSource): ContentLocalDataSource

    @Binds
    fun contentVersionStore(impl: PreferencesStore): ContentVersionStore

    @Binds
    fun legacyContentCache(impl: FileLegacyContentCache): LegacyContentCache

    @Binds
    fun networkMonitor(impl: AndroidNetworkMonitor): NetworkMonitor

    @Binds
    fun reminderScheduler(impl: WorkManagerReminderScheduler): ReminderScheduler

    @Binds
    fun backgroundSync(impl: WorkManagerBackgroundSync): BackgroundSync

    // Not a singleton: each notes screen reads, stops and releases its own.
    @Binds
    fun narrator(impl: AndroidNarrator): Narrator

    @Binds
    fun widgetUpdater(impl: AppWidgetUpdater): WidgetUpdater
}
