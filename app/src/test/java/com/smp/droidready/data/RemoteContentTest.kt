package com.smp.droidready.data

import com.smp.droidready.data.remote.ContentApi
import com.smp.droidready.data.remote.RetrofitContentDataSource
import com.smp.droidready.data.remote.VersionDto
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import retrofit2.HttpException

class RemoteContentTest {
    private var server: HttpServer? = null
    private val requests = mutableListOf<Pair<String, String?>>()

    @AfterEach
    fun stopServer() {
        server?.stop(0)
    }

    /** A web server on this computer only. Returns its address, without a final slash. */
    private fun serve(status: Int = 200, answers: Map<String, String> = emptyMap()): String {
        val started = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        started.createContext("/") { exchange ->
            requests += exchange.requestURI.toString() to
                exchange.requestHeaders.getFirst("Cache-Control")
            val body = answers[exchange.requestURI.path].orEmpty().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        started.start()
        server = started
        return "http://127.0.0.1:${started.address.port}/content"
    }

    private fun source(api: ContentApi) = RetrofitContentDataSource(api, Dispatchers.Unconfined)

    private fun answering(bytes: ByteArray) = object : ContentApi {
        override suspend fun version() = VersionDto(1, 1, "")

        override suspend fun content(version: Int): ResponseBody = bytes.toResponseBody()
    }

    @Test
    fun theVersionFileIsFetchedFreshAndUnknownFieldsAreIgnored() = runBlocking {
        val address = serve(
            answers = mapOf(
                "/content/version.json" to
                    """{"schemaVersion":1,"version":13,"sha256":"abc","added":true}""",
            ),
        )

        val version = source(RetrofitContentDataSource.createApi(address)).version()

        assertEquals(VersionDto(1, 13, "abc"), version)
        assertEquals("/content/version.json" to "no-cache", requests.single())
    }

    @ParameterizedTest(name = "base address ending \"{0}\"")
    @ValueSource(strings = ["", "/"])
    fun theContentAddressCarriesTheVersionToAvoidOldCopies(ending: String) = runBlocking {
        val address = serve(answers = mapOf("/content/questions.json" to "{}"))

        val bytes = source(RetrofitContentDataSource.createApi(address + ending)).content(13)

        assertEquals("{}", bytes.decodeToString())
        assertEquals("/content/questions.json?v=13", requests.single().first)
    }

    @ParameterizedTest(name = "status {0}")
    @ValueSource(ints = [404, 500])
    fun aServerErrorIsReported(status: Int) {
        val api = RetrofitContentDataSource.createApi(serve(status))
        assertThrows<HttpException> { runBlocking { source(api).version() } }
    }

    @ParameterizedTest(name = "{0} bytes over the limit accepted: {1}")
    @CsvSource("0, true", "1, false")
    fun aFileLargerThanTheLimitIsRejected(over: Int, accepted: Boolean) {
        val source = source(answering(ByteArray(8 * 1024 * 1024 + over)))
        val result = runCatching { runBlocking { source.content(1) } }
        assertEquals(accepted, result.isSuccess)
        if (!accepted) assertEquals(IOException::class.java, result.exceptionOrNull()?.javaClass)
    }
}
