package com.smp.droidready.domain.usecase

import com.smp.droidready.domain.repository.WidgetUpdater
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import com.smp.droidready.domain.repository.NetworkMonitor
import com.smp.droidready.domain.repository.SettingsRepository
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.model.SyncStatus
import com.smp.droidready.domain.repository.ContentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class ObserveContentUseCase @Inject constructor(private val repository: ContentRepository) {
    operator fun invoke(): Flow<StudyContent> = repository.content
}

class ObserveSyncStatusUseCase @Inject constructor(private val repository: ContentRepository) {
    operator fun invoke(): StateFlow<SyncStatus> = repository.syncStatus
}

class SyncContentUseCase @Inject constructor(
    private val repository: ContentRepository,
    private val settings: SettingsRepository,
    private val network: NetworkMonitor,
    private val widgets: WidgetUpdater,
) {
    /**
     * [requested] is true when the user asked for the check, which then runs on any
     * network. The first download also does, since the app is empty without it.
     */
    suspend operator fun invoke(requested: Boolean): SyncResult {
        if (!requested && network.isMetered() && settings.settings.first().wifiOnly &&
            !repository.content.first().isEmpty
        ) {
            return SyncResult.WaitingForWifi
        }
        val result = repository.sync()
        if (result is SyncResult.Updated) widgets.refresh()
        return result
    }
}

class ObserveLastSyncedUseCase @Inject constructor(private val repository: ContentRepository) {
    operator fun invoke(): Flow<Long?> = repository.lastSynced
}

class GetContentVersionUseCase @Inject constructor(private val repository: ContentRepository) {
    suspend operator fun invoke(): Int? = repository.contentVersion()
}
