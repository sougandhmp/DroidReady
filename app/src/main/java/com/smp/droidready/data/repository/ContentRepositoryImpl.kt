package com.smp.droidready.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import com.smp.droidready.core.di.IoDispatcher
import com.smp.droidready.data.local.LegacyContentCache
import android.database.SQLException
import com.smp.droidready.data.local.ContentLocalDataSource
import com.smp.droidready.data.preferences.ContentVersionStore
import com.smp.droidready.data.remote.ContentDto
import com.smp.droidready.data.remote.ContentRemoteDataSource
import com.smp.droidready.data.remote.toDomain
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.SyncError
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.model.SyncStatus
import com.smp.droidready.domain.repository.ContentRepository
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

/**
 * Room is the source of truth: the app only ever reads from it. A sync downloads new
 * content when the server's version is higher, and writes it to Room in one transaction,
 * so a failure leaves the previous content untouched.
 */
@Singleton
class ContentRepositoryImpl @Inject constructor(
    private val remote: ContentRemoteDataSource,
    private val local: ContentLocalDataSource,
    private val versionStore: ContentVersionStore,
    private val legacyCache: LegacyContentCache,
    private val time: TimeSource,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ContentRepository {
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)

    override val content: Flow<StudyContent> get() = local.content

    override val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    override val lastSynced: Flow<Long?> get() = versionStore.lastSyncedTime()

    override suspend fun contentVersion(): Int? = versionStore.contentVersion()

    // The app launch and the background worker can both ask; one runs at a time.
    override suspend fun sync(): SyncResult = mutex.withLock {
        _syncStatus.value = SyncStatus.Syncing
        var status: SyncStatus = SyncStatus.Idle
        try {
            val result = withContext(ioDispatcher) { download() }
            if (result is SyncResult.Failed) {
                status = SyncStatus.Failed(result.error)
            } else {
                versionStore.setLastSynced(time.now())
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = e.toSyncError() ?: throw e
            status = SyncStatus.Failed(error)
            SyncResult.Failed(error)
        } finally {
            _syncStatus.value = status
        }
    }

    private suspend fun download(): SyncResult {
        val latest = remote.version()
        if (latest.schemaVersion != SCHEMA_VERSION) return SyncResult.Failed(SyncError.AppTooOld)

        val saved = versionStore.contentVersion()
        // An empty database is filled even if a version was recorded, e.g. after a partial
        // restore from backup.
        if (saved != null && latest.version <= saved && !local.isEmpty()) return SyncResult.UpToDate

        val bytes = remote.content(latest.version)
        if (sha256(bytes) != latest.sha256) return SyncResult.Failed(SyncError.ContentMismatch)
        val dto = json.decodeFromString<ContentDto>(bytes.decodeToString())
        require(dto.schemaVersion == SCHEMA_VERSION && dto.version == latest.version) {
            "questions.json doesn't match version.json"
        }

        local.replace(dto.toDomain())
        // Saved only after the content is stored. If this is interrupted, the next sync
        // downloads the same version again, which is harmless.
        versionStore.setContentVersion(latest.version)
        legacyCache.delete()
        return SyncResult.Updated(latest.version)
    }

    private fun Exception.toSyncError(): SyncError? = when (this) {
        is UnknownHostException -> SyncError.NoConnection
        is ConnectException, is SocketTimeoutException -> SyncError.Unreachable
        is HttpException -> SyncError.Server
        // SerializationException is an IllegalArgumentException.
        is SerializationException, is IllegalArgumentException -> SyncError.InvalidContent
        is IOException -> SyncError.Unreachable
        is SQLException -> SyncError.Storage
        else -> null
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private companion object {
        const val SCHEMA_VERSION = 1
    }
}
