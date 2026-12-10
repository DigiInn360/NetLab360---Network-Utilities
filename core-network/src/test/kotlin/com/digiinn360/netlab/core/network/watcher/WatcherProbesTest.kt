package com.digiinn360.netlab.core.network.watcher

import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingRepository
import com.digiinn360.netlab.core.network.ping.PingRequest
import com.digiinn360.netlab.core.network.ping.PingStatus
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import javax.net.ssl.SSLHandshakeException

@DisplayName("Watcher probes")
class WatcherProbesTest {
    private fun target(
        method: WatchMethod,
        host: String = "127.0.0.1",
        port: Int = WatchTarget.DEFAULT_TCP_PORT,
        url: String = "",
        bodyContains: String = "",
        statusMin: Int = 200,
        statusMax: Int = 399,
    ) = WatchTarget(
        id = "t",
        name = "",
        host = host,
        method = method,
        port = port,
        url = url,
        bodyContains = bodyContains,
        statusMin = statusMin,
        statusMax = statusMax,
    )

    @Nested
    inner class Failures {
        @Test
        fun `exceptions map to user facing failure codes`() {
            assertEquals(WatchFailure.UNRESOLVED, WatchFailures.classify(UnknownHostException("x")))
            assertEquals(WatchFailure.TIMEOUT, WatchFailures.classify(SocketTimeoutException()))
            assertEquals(WatchFailure.REFUSED, WatchFailures.classify(ConnectException()))
            assertEquals(WatchFailure.UNREACHABLE, WatchFailures.classify(NoRouteToHostException()))
            assertEquals(WatchFailure.TLS, WatchFailures.classify(SSLHandshakeException("bad cert")))
            assertEquals(WatchFailure.ERROR, WatchFailures.classify(IOException()))
        }

        @Test
        fun `method probe routes by check method`() =
            runTest {
                val icmp = WatcherProbe { WatchCheck(1, up = true, latencyMs = 1) }
                val tcp = WatcherProbe { WatchCheck(2, up = true, latencyMs = 2) }
                val http = WatcherProbe { WatchCheck(3, up = true, latencyMs = 3) }
                val probe = MethodWatcherProbe(icmp, tcp, http)
                assertEquals(1L, probe.check(target(WatchMethod.ICMP)).timestampMillis)
                assertEquals(2L, probe.check(target(WatchMethod.TCP)).timestampMillis)
                assertEquals(3L, probe.check(target(WatchMethod.HTTP)).timestampMillis)
            }
    }

    @Nested
    inner class Tcp {
        private var server: ServerSocket? = null

        @AfterEach
        fun close() {
            server?.close()
        }

        @Test
        fun `open port is up with a latency`() =
            runTest {
                val open = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).also { server = it }
                val check = TcpWatcherProbe(wallClock = { 42L }).check(target(WatchMethod.TCP, port = open.localPort))
                assertTrue(check.up)
                assertEquals(42L, check.timestampMillis)
                assertNotNull(check.latencyMs)
                assertNull(check.failure)
            }

        @Test
        fun `closed port is down and refused`() =
            runTest {
                val port = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }
                val check = TcpWatcherProbe().check(target(WatchMethod.TCP, port = port))
                assertFalse(check.up)
                assertEquals(WatchFailure.REFUSED, check.failure)
            }

        @Test
        fun `unresolvable host is down and unresolved`() =
            runTest {
                val probe = TcpWatcherProbe(resolve = { throw UnknownHostException(it) })
                val check = probe.check(target(WatchMethod.TCP, host = "nope.invalid"))
                assertFalse(check.up)
                assertEquals(WatchFailure.UNRESOLVED, check.failure)
            }

        @Test
        fun `a stuck name lookup is bounded and reported as a timeout`() =
            runTest {
                val release = CountDownLatch(1)
                try {
                    val probe =
                        TcpWatcherProbe(
                            timeoutMs = 100,
                            resolve = {
                                // Like the platform resolver: ignores interrupts until released.
                                while (true) {
                                    try {
                                        release.await()
                                        break
                                    } catch (_: InterruptedException) {
                                        // keep blocking
                                    }
                                }
                                throw UnknownHostException(it)
                            },
                        )
                    val check = probe.check(target(WatchMethod.TCP, host = "slow.example"))
                    assertFalse(check.up)
                    assertEquals(WatchFailure.TIMEOUT, check.failure)
                } finally {
                    release.countDown()
                }
            }
    }

    @Nested
    inner class Http {
        private var server: HttpServer? = null

        @AfterEach
        fun stop() {
            server?.stop(0)
        }

        private fun serve(
            status: Int,
            body: String,
        ): String {
            val http = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
            http.createContext("/") { exchange ->
                val bytes = body.toByteArray()
                exchange.sendResponseHeaders(status, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            http.start()
            server = http
            return "http://127.0.0.1:${http.address.port}/health"
        }

        @Test
        fun `status in range is up`() =
            runTest {
                val url = serve(200, "all good")
                val check = HttpWatcherProbe().check(target(WatchMethod.HTTP, url = url))
                assertTrue(check.up)
                assertEquals(200, check.httpStatus)
                assertNotNull(check.latencyMs)
            }

        @Test
        fun `status out of range is down with the status`() =
            runTest {
                val url = serve(503, "maintenance")
                val check = HttpWatcherProbe().check(target(WatchMethod.HTTP, url = url))
                assertFalse(check.up)
                assertEquals(WatchFailure.HTTP_STATUS, check.failure)
                assertEquals(503, check.httpStatus)
            }

        @Test
        fun `body text must be present when asked`() =
            runTest {
                val url = serve(200, "{\"status\":\"OK\"}")
                val needle = "\"status\":\"ok\""
                val ok = HttpWatcherProbe().check(target(WatchMethod.HTTP, url = url, bodyContains = needle))
                val missing = HttpWatcherProbe().check(target(WatchMethod.HTTP, url = url, bodyContains = "healthy"))
                assertTrue(ok.up)
                assertFalse(missing.up)
                assertEquals(WatchFailure.BODY_MISMATCH, missing.failure)
            }

        @Test
        fun `error bodies are read for wide status ranges`() =
            runTest {
                val url = serve(404, "not here")
                val check =
                    HttpWatcherProbe().check(
                        target(
                            WatchMethod.HTTP,
                            url = url,
                            statusMin = 200,
                            statusMax = 499,
                            bodyContains = "not here",
                        ),
                    )
                assertTrue(check.up)
            }

        @Test
        fun `connection failures are down`() =
            runTest {
                val port = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }
                val closed = target(WatchMethod.HTTP, url = "http://127.0.0.1:$port/")
                val check = HttpWatcherProbe().check(closed)
                assertFalse(check.up)
                assertEquals(WatchFailure.REFUSED, check.failure)
            }

        @Test
        fun `body reads are capped`() {
            val bytes = HttpWatcherProbe.readCapped(ByteArrayInputStream(ByteArray(100_000)), 10_000)
            assertEquals(10_000, bytes.size)
        }
    }

    @Nested
    inner class Icmp {
        private fun repo(packets: Flow<PingPacketResult>): PingRepository =
            object : PingRepository {
                override fun ping(request: PingRequest): Flow<PingPacketResult> = packets

                override fun continuousPing(request: PingRequest): Flow<PingPacketResult> = emptyFlow()
            }

        private fun packet(
            seq: Int,
            status: PingStatus,
            rtt: Long? = null,
            unresolved: Boolean = false,
        ) = PingPacketResult(sequence = seq, host = "h", rtTimeMs = rtt, status = status, unresolvedHost = unresolved)

        @Test
        fun `first reply wins even after a dropped packet`() =
            runTest {
                val probe =
                    IcmpWatcherProbe(
                        repo(flowOf(packet(1, PingStatus.TIMEOUT), packet(2, PingStatus.SUCCESS, rtt = 7))),
                        wallClock = { 9L },
                    )
                val check = probe.check(target(WatchMethod.ICMP))
                assertTrue(check.up)
                assertEquals(7L, check.latencyMs)
                assertEquals(9L, check.timestampMillis)
            }

        @Test
        fun `no reply reports the last failure`() =
            runTest {
                val lost = flowOf(packet(1, PingStatus.TIMEOUT), packet(2, PingStatus.TIMEOUT))
                val timeouts = IcmpWatcherProbe(repo(lost))
                assertEquals(WatchFailure.TIMEOUT, timeouts.check(target(WatchMethod.ICMP)).failure)
                val unresolved = IcmpWatcherProbe(repo(flowOf(packet(1, PingStatus.ERROR, unresolved = true))))
                assertEquals(WatchFailure.UNRESOLVED, unresolved.check(target(WatchMethod.ICMP)).failure)
                val empty = IcmpWatcherProbe(repo(emptyFlow()))
                assertEquals(WatchFailure.ERROR, empty.check(target(WatchMethod.ICMP)).failure)
            }

        @Test
        fun `engine exceptions become a down check`() =
            runTest {
                val probe = IcmpWatcherProbe(repo(flow { throw IllegalStateException("boom") }))
                val check = probe.check(target(WatchMethod.ICMP))
                assertFalse(check.up)
                assertEquals(WatchFailure.ERROR, check.failure)
            }

        @Test
        fun `failure mapping covers unreachable and errors`() {
            assertEquals(WatchFailure.UNREACHABLE, IcmpWatcherProbe.failureOf(packet(1, PingStatus.UNREACHABLE)))
            assertEquals(WatchFailure.ERROR, IcmpWatcherProbe.failureOf(packet(1, PingStatus.ERROR)))
            assertEquals(WatchFailure.ERROR, IcmpWatcherProbe.failureOf(null))
        }
    }
}
