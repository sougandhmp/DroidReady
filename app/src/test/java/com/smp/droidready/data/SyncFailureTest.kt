package com.smp.droidready.data

import com.smp.droidready.case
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
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import retrofit2.HttpException
import retrofit2.Response

class SyncFailureTest {
    private fun failingWith(failure: Throwable) = ContentRepositoryImpl(
        remote = object : ContentRemoteDataSource {
            override suspend fun version(): VersionDto = throw failure

            override suspend fun content(version: Int): ByteArray = ByteArray(0)
        },
        local = object : ContentLocalDataSource {
            override val content = emptyFlow<StudyContent>()

            override suspend fun isEmpty() = true

            override suspend fun replace(content: StudyContent) = Unit
        },
        versionStore = object : ContentVersionStore {
            override suspend fun contentVersion() = 4

            override suspend fun setContentVersion(version: Int) = Unit

            override suspend fun setLastSynced(time: Long) = Unit

            override fun lastSyncedTime() = emptyFlow<Long?>()
        },
        legacyCache = { },
        time = { 0L },
        ioDispatcher = Dispatchers.Unconfined,
    )

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedFailures")
    fun aFailureIsReportedAsTheMatchingError(case: Pair<Exception, SyncError>) = runTest {
        val (failure, error) = case
        val repository = failingWith(failure)

        assertEquals(SyncResult.Failed(error), repository.sync())
        assertEquals(SyncStatus.Failed(error), repository.syncStatus.value)
        assertEquals(4, repository.contentVersion())
    }

    /** A programming error or a cancellation must not be turned into a sync error. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("unexpectedFailures")
    fun otherFailuresArePassedOnAndSyncingStops(failure: Throwable) = runTest {
        val repository = failingWith(failure)

        val thrown = runCatching { repository.sync() }.exceptionOrNull()

        assertSame(failure.javaClass, thrown?.javaClass)
        assertEquals(SyncStatus.Idle, repository.syncStatus.value)
    }

    companion object {
        @JvmStatic
        fun expectedFailures() = listOf(
            UnknownHostException() to SyncError.NoConnection,
            ConnectException() to SyncError.Unreachable,
            SocketTimeoutException() to SyncError.Unreachable,
            IOException() to SyncError.Unreachable,
            HttpException(Response.error<Unit>(500, "".toResponseBody())) to SyncError.Server,
            SerializationException() to SyncError.InvalidContent,
            IllegalArgumentException() to SyncError.InvalidContent,
        )

        @JvmStatic
        fun unexpectedFailures() = listOf(
            case("programming error", IllegalStateException()),
            case("cancellation", CancellationException()),
        )
    }
}
