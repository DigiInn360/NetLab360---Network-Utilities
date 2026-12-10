package com.digiinn360.netlab.core.network.ping

import com.digiinn360.netlab.core.network.httprobe.engine.HttpEngine
import com.digiinn360.netlab.core.network.httprobe.engine.HttpEngineCall
import com.digiinn360.netlab.core.network.httprobe.engine.HttpEngineRequest
import com.digiinn360.netlab.core.network.httprobe.engine.HttpEngineResponse
import com.digiinn360.netlab.core.network.httprobe.engine.HttpTimings
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException

class HttpPingEngineTest {
    private val request =
        PingRequest(
            host = "example.com",
            resolvedIp = "192.0.2.10",
            count = 1,
            timeoutMs = 2_000,
            intervalMs = 0,
            method = PingMethod.HTTP,
        )

    private val sentRequests = mutableListOf<HttpEngineRequest>()
    private val call: HttpEngineCall = mockk(relaxed = true)
    private val transport: HttpEngine =
        mockk {
            every { newCall(capture(sentRequests)) } returns call
        }

    private fun response(
        status: Int,
        ttfbMs: Long? = 42,
        dnsMs: Long? = null,
    ) = HttpEngineResponse(
        statusCode = status,
        statusMessage = "",
        headers = emptyMap(),
        body = null,
        protocol = "http/1.1",
        timings = HttpTimings(dnsMs = dnsMs, ttfbMs = ttfbMs),
    )

    @Test
    fun `response is a reply carrying its status code and time to first byte`() =
        runTest {
            coEvery { call.execute() } returns response(200, ttfbMs = 42)

            val packet = HttpPingEngine { transport }.ping(request).toList().single()

            assertEquals(PingStatus.SUCCESS, packet.status)
            assertEquals(42L, packet.rtTimeMs)
            assertEquals(200, packet.httpStatus)
        }

    @Test
    fun `plain host is requested over https with HEAD and the request timeout`() =
        runTest {
            coEvery { call.execute() } returns response(200)

            HttpPingEngine { transport }.ping(request).toList()

            val sent = sentRequests.single()
            assertEquals("https://example.com/", sent.url)
            assertEquals("HEAD", sent.method)
            assertEquals(2_000, sent.timeoutMs)
            assertNull(sent.body)
        }

    @Test
    fun `explicit url is requested as given`() =
        runTest {
            coEvery { call.execute() } returns response(204)

            HttpPingEngine { transport }
                .ping(request.copy(url = "http://example.com:8080/health"))
                .toList()

            assertEquals("http://example.com:8080/health", sentRequests.single().url)
        }

    @Test
    fun `server error status still counts as a reply`() =
        runTest {
            coEvery { call.execute() } returns response(503)

            val packet = HttpPingEngine { transport }.ping(request).toList().single()

            assertEquals(PingStatus.SUCCESS, packet.status)
            assertEquals(503, packet.httpStatus)
        }

    @Test
    fun `HEAD rejected with 405 is retried with GET and the run keeps GET`() =
        runTest {
            coEvery { call.execute() } returnsMany listOf(response(405), response(200), response(200))

            val packets = HttpPingEngine { transport }.ping(request.copy(count = 2)).toList()

            assertEquals(listOf("HEAD", "GET", "GET"), sentRequests.map { it.method })
            assertEquals(listOf(200, 200), packets.map { it.httpStatus })
            assertEquals(listOf(1, 2), packets.map { it.sequence })
        }

    @Test
    fun `HEAD rejection is remembered across one-probe calls of a continuous run`() =
        runTest {
            coEvery { call.execute() } returnsMany listOf(response(405), response(200), response(200))
            val engine = HttpPingEngine { transport }

            val first = engine.ping(request.copy(count = 1)).toList().single()
            val second = engine.ping(request.copy(count = 1)).toList().single()

            assertEquals(listOf("HEAD", "GET", "GET"), sentRequests.map { it.method })
            assertEquals("GET", first.httpMethod)
            assertEquals("GET", second.httpMethod)
        }

    @Test
    fun `HEAD rejection for one url does not change another url`() =
        runTest {
            coEvery { call.execute() } returnsMany listOf(response(405), response(200), response(200))
            val engine = HttpPingEngine { transport }

            engine.ping(request.copy(url = "https://example.com/a")).toList()
            engine.ping(request.copy(url = "https://example.com/b")).toList()

            assertEquals(listOf("HEAD", "GET", "HEAD"), sentRequests.map { it.method })
        }

    @Test
    fun `reply time excludes the dns lookup`() =
        runTest {
            coEvery { call.execute() } returns response(200, ttfbMs = 120, dnsMs = 30)

            val packet = HttpPingEngine { transport }.ping(request).toList().single()

            assertEquals(90L, packet.rtTimeMs)
            assertEquals("HEAD", packet.httpMethod)
        }

    @Test
    fun `missing engine timing falls back to measured time`() =
        runTest {
            coEvery { call.execute() } returns response(200, ttfbMs = null)

            val packet = HttpPingEngine { transport }.ping(request).toList().single()

            assertEquals(PingStatus.SUCCESS, packet.status)
            assertEquals(true, (packet.rtTimeMs ?: -1L) >= 0L)
        }

    @Test
    fun `timeout is a timeout`() =
        runTest {
            coEvery { call.execute() } throws SocketTimeoutException("timeout")

            val packet = HttpPingEngine { transport }.ping(request).toList().single()

            assertEquals(PingStatus.TIMEOUT, packet.status)
            assertNull(packet.httpStatus)
        }

    @Test
    fun `connection failure and tls failure are unreachable`() =
        runTest {
            coEvery { call.execute() } throws IOException("Connection reset") andThenThrows
                SSLHandshakeException("bad certificate")

            val packets = HttpPingEngine { transport }.ping(request.copy(count = 2)).toList()

            assertEquals(listOf(PingStatus.UNREACHABLE, PingStatus.UNREACHABLE), packets.map { it.status })
            assertEquals("bad certificate", packets[1].errorMessage)
        }

    @Test
    fun `unusable url is an error`() =
        runTest {
            val rejecting: HttpEngine =
                mockk {
                    every { newCall(any()) } throws IllegalArgumentException("Invalid URL")
                }

            val packet = HttpPingEngine { rejecting }.ping(request).toList().single()

            assertEquals(PingStatus.ERROR, packet.status)
            assertEquals("Invalid URL", packet.errorMessage)
        }

    @Test
    fun `each probe closes its call`() =
        runTest {
            coEvery { call.execute() } returns response(200)

            HttpPingEngine { transport }.ping(request.copy(count = 3)).toList()

            verify(exactly = 3) { call.close() }
        }
}
