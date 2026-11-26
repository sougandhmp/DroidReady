package com.smp.droidready.data.sync

import com.smp.droidready.domain.repository.BackgroundSync
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import androidx.hilt.work.HiltWorker
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.usecase.SyncContentUseCase
import java.util.concurrent.TimeUnit

/** Checks for new content in the background. */
@HiltWorker
class ContentSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val syncContent: SyncContentUseCase,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val result = syncContent(requested = false)
        return when {
            result !is SyncResult.Failed -> Result.success()
            result.error.isTemporary && runAttemptCount < MAX_RETRIES -> Result.retry()
            // Periodic work still runs again next time after a failure.
            else -> Result.failure()
        }
    }

    companion object {
        const val WORK_NAME = "content-sync"
        private const val MAX_RETRIES = 3
        const val INTERVAL_HOURS = 24L

    }
}

class WorkManagerBackgroundSync @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : BackgroundSync {
    override fun schedule(wifiOnly: Boolean) {
        val network = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request = PeriodicWorkRequestBuilder<ContentSyncWorker>(
            ContentSyncWorker.INTERVAL_HOURS, TimeUnit.HOURS,
        )
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ContentSyncWorker.WORK_NAME,
            // Keeps the existing schedule across launches, but applies changes to it.
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
