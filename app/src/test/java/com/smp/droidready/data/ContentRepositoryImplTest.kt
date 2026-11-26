package com.smp.droidready.data

import com.smp.droidready.data.local.ContentLocalDataSource
import com.smp.droidready.data.preferences.ContentVersionStore
import com.smp.droidready.data.remote.ContentRemoteDataSource
import com.smp.droidready.data.remote.VersionDto
import com.smp.droidready.data.repository.ContentRepositoryImpl
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.SyncError
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.model.SyncStatus
import java.io.IOException
import java.net.UnknownHostException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ContentRepositoryImplTest {
    private class FakeRemote : ContentRemoteDataSource {
        var pointer = VersionDto(1, 0, "")
        var body = ""
        var failure: IOException? = null
        var downloads = 0

        fun publish(version: Int, title: String = "Kotlin", json: String = valid(version, title)) {
            body = json
            val hash = MessageDigest.getInstance("SHA-256").digest(json.toByteArray())
                .joinToString("") { "%02x".format(it) }
            pointer = VersionDto(1, version, hash)
        }

        override suspend fun version() = failure?.let { throw it } ?: pointer

        override suspend fun content(version: Int): ByteArray {
            downloads++
            return body.toByteArray()
        }
    }

    private class FakeLocal : ContentLocalDataSource {
        override val content = MutableStateFlow(StudyContent())
        var failWrites = false

        override suspend fun isEmpty() = content.value.isEmpty

        override suspend fun replace(content: StudyContent) {
            if (failWrites) throw IOException("disk full")
            this.content.value = content
        }
    }

    private class FakeVersions : ContentVersionStore {
        var saved: Int? = null
        val syncedAt = MutableStateFlow<Long?>(null)

        override suspend fun setLastSynced(time: Long) {
            syncedAt.value = time
        }

        override fun lastSyncedTime() = syncedAt

        override suspend fun contentVersion() = saved

        override suspend fun setContentVersion(version: Int) {
            saved = version
        }
    }

    private val remote = FakeRemote()
    private val local = FakeLocal()
    private val versions = FakeVersions()
    private var cacheCleared = 0
    private val repository =
        ContentRepositoryImpl(
            remote, local, versions, { cacheCleared++ }, { 777L }, Dispatchers.Unconfined,
        )

    private val title get() = local.content.value.topics.firstOrNull()?.title

    @Test
    fun firstSyncStoresContentThenTheVersion() = runTest {
        remote.publish(3)
        assertEquals(SyncResult.Updated(3), repository.sync())
        assertEquals("Kotlin", title)
        assertEquals(3, versions.saved)
        assertEquals(1, cacheCleared)
    }

    @Test
    fun sameOrLowerVersionIsNotDownloaded() = runTest {
        remote.publish(3)
        repository.sync()
        assertEquals(SyncResult.UpToDate, repository.sync())
        remote.publish(2, "Old")
        assertEquals(SyncResult.UpToDate, repository.sync())
        assertEquals(1, remote.downloads)
        assertEquals("Kotlin", title)
    }

    @Test
    fun higherVersionReplacesContent() = runTest {
        remote.publish(3)
        repository.sync()
        remote.publish(4, "New")
        assertEquals(SyncResult.Updated(4), repository.sync())
        assertEquals("New", title)
    }

    @Test
    fun emptyDatabaseIsRefilledEvenIfAVersionIsRecorded() = runTest {
        versions.saved = 9
        remote.publish(3)
        assertEquals(SyncResult.Updated(3), repository.sync())
    }

    @Test
    fun checksumMismatchKeepsTheSavedContent() = runTest {
        remote.publish(1)
        repository.sync()
        remote.publish(2, "New")
        remote.body = "stale file from a cache"
        assertFails(SyncError.ContentMismatch)
    }

    @Test
    fun invalidContentKeepsTheSavedContent() = runTest {
        remote.publish(1)
        repository.sync()
        val broken = listOf(
            "not json",
            valid(2, "New").replace("\"questions\":[", "\"questions\":[],\"x\":["),
            valid(2, "New").replace("\"topic\":\"kotlin\"", "\"topic\":\"missing\""),
            // The file says a different version from version.json.
            valid(7, "New"),
        )
        broken.forEach {
            remote.publish(2, json = it)
            assertFails(SyncError.InvalidContent)
        }
    }

    @Test
    fun aNewerSchemaAsksForAnAppUpdate() = runTest {
        remote.publish(1)
        repository.sync()
        remote.publish(2)
        remote.pointer = remote.pointer.copy(schemaVersion = 2)
        assertFails(SyncError.AppTooOld)
    }

    @Test
    fun failedWriteDoesNotRecordTheVersion() = runTest {
        remote.publish(1)
        local.failWrites = true
        repository.sync()
        assertEquals(null, versions.saved)
    }

    @Test
    fun offlineIsReportedAndClearedByTheNextSuccess() = runTest {
        remote.failure = UnknownHostException()
        assertEquals(SyncResult.Failed(SyncError.NoConnection), repository.sync())
        assertEquals(SyncStatus.Failed(SyncError.NoConnection), repository.syncStatus.value)
        remote.failure = null
        remote.publish(1)
        repository.sync()
        assertEquals(SyncStatus.Idle, repository.syncStatus.value)
    }

    @Test
    fun lastSyncedIsRecordedOnlyOnSuccess() = runTest {
        remote.failure = UnknownHostException()
        repository.sync()
        assertEquals(null, versions.syncedAt.value)
        remote.failure = null
        remote.publish(1)
        repository.sync()
        assertEquals(777L, versions.syncedAt.value)
    }

    private suspend fun assertFails(error: SyncError) {
        assertEquals(SyncResult.Failed(error), repository.sync())
        assertEquals("Kotlin", title)
        assertEquals(1, versions.saved)
    }

    private companion object {
        fun valid(version: Int, title: String) =
            """{"schemaVersion":1,"version":$version,""" +
                """"topics":[{"id":"kotlin","number":1,"title":"$title","notes":"# $title"}],""" +
                """"questions":[{"id":"q","topic":"kotlin","text":"?","answer":"a","level":"Easy"}],""" +
                """"quiz":[]}"""
    }
}
