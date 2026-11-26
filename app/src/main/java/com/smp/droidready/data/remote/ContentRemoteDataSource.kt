package com.smp.droidready.data.remote

import javax.inject.Inject
import com.smp.droidready.core.di.IoDispatcher
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

interface ContentRemoteDataSource {
    suspend fun version(): VersionDto

    suspend fun content(version: Int): ByteArray
}

class RetrofitContentDataSource @Inject constructor(
    private val api: ContentApi,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ContentRemoteDataSource {
    override suspend fun version(): VersionDto = api.version()

    override suspend fun content(version: Int): ByteArray = withContext(ioDispatcher) {
        api.content(version).use { body ->
            val source = body.source()
            // True if at least one byte more than the limit is available.
            if (source.request(MAX_BYTES + 1)) throw IOException("The content file is too large")
            source.readByteArray()
        }
    }

    companion object {
        private const val MAX_BYTES = 8L * 1024 * 1024
        private const val TIMEOUT_SECONDS = 20L

        fun createApi(baseUrl: String): ContentApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
            val json = Json { ignoreUnknownKeys = true }
            return Retrofit.Builder()
                .baseUrl(baseUrl.trimEnd('/') + "/")
                .client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ContentApi::class.java)
        }
    }
}
