package com.digiinn360.netlab.core.network.ping

import com.digiinn360.netlab.core.network.HostResolver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PingRepositoryMethodTest {
    private val seen = mutableListOf<Pair<PingEngineKind, PingRequest>>()

    private fun engine(
        kind: PingEngineKind,
        status: PingStatus = PingStatus.SUCCESS,
    ) = object : PingEngine {
        override val kind = kind
        override val isAvailable = true

        override fun ping(request: PingRequest): Flow<PingPacketResult> =
            flow {
                seen += kind to request
                val total = if (request.count == 0) 1 else request.count
                repeat(total) { index ->
                    emit(
                        PingPacketResult(
                            sequence = index + 1,
                            host = request.host,
                            rtTimeMs = 5L.takeIf { status == PingStatus.SUCCESS },
                            status = status,
                            httpStatus = 200.takeIf { kind == PingEngineKind.HTTP },
                        ),
                    )
                }
            }
    }

    private fun repository(
        icmp: PingEngine = engine(PingEngineKind.ICMP),
        tcp: PingEngine = engine(PingEngineKind.TCP),
        http: PingEngine = engine(PingEngineKind.HTTP),
    ) = PingRepositoryImpl(
        engines = listOf(icmp),
        resolver = HostResolver { "192.0.2.10" },
        tcpEngine = tcp,
        httpEngine = http,
    )

    @Test
    fun `icmp requests keep using the configured engines`() =
        runTest {
            val packets = repository().ping(PingRequest("example.com", count = 2, timeoutMs = 100)).toList()

            assertEquals(listOf(PingEngineKind.ICMP), seen.map { it.first })
            assertTrue(packets.all { it.engine == PingEngineKind.ICMP })
        }

    @Test
    fun `tcp requests use the tcp probe with the resolved address and port`() =
        runTest {
            val repo = repository()
            val packets =
                repo
                    .ping(
                        PingRequest("example.com", count = 3, timeoutMs = 100, method = PingMethod.TCP, port = 22),
                    ).toList()

            val (kind, request) = seen.single()
            assertEquals(PingEngineKind.TCP, kind)
            assertEquals("192.0.2.10", request.resolvedIp)
            assertEquals(22, request.port)
            assertEquals(3, packets.size)
            assertTrue(packets.all { it.engine == PingEngineKind.TCP })
            assertEquals(PingEngineKind.TCP, repo.lastEngineUsed.value)
        }

    @Test
    fun `http requests use the http probe and keep the url and status codes`() =
        runTest {
            val packets =
                repository()
                    .ping(
                        PingRequest(
                            "example.com",
                            count = 2,
                            timeoutMs = 100,
                            method = PingMethod.HTTP,
                            url = "https://example.com/health",
                        ),
                    ).toList()

            val (kind, request) = seen.single()
            assertEquals(PingEngineKind.HTTP, kind)
            assertEquals("https://example.com/health", request.url)
            assertEquals(listOf(200, 200), packets.map { it.httpStatus })
            assertTrue(packets.all { it.engine == PingEngineKind.HTTP })
        }

    @Test
    fun `tcp never falls back to an icmp engine`() =
        runTest {
            val packets =
                repository(tcp = engine(PingEngineKind.TCP, PingStatus.ERROR))
                    .ping(PingRequest("example.com", count = 1, timeoutMs = 100, method = PingMethod.TCP))
                    .toList()

            assertEquals(listOf(PingEngineKind.TCP), seen.map { it.first })
            assertEquals(PingStatus.ERROR, packets.single().status)
        }

    @Test
    fun `continuous tcp ping probes one packet at a time on the tcp engine`() =
        runTest {
            val packets =
                PingRepositoryImpl(
                    engines = listOf(engine(PingEngineKind.ICMP)),
                    delayBetweenProbesMs = 0,
                    resolver = HostResolver { "192.0.2.10" },
                    tcpEngine = engine(PingEngineKind.TCP),
                    httpEngine = engine(PingEngineKind.HTTP),
                ).continuousPing(
                    PingRequest("example.com", count = 0, timeoutMs = 100, intervalMs = 0, method = PingMethod.TCP, port = 80),
                ).take(3)
                    .toList()

            assertEquals(listOf(1, 2, 3), packets.map { it.sequence })
            assertTrue(seen.all { it.first == PingEngineKind.TCP && it.second.count == 1 && it.second.port == 80 })
            assertTrue(packets.all { it.engine == PingEngineKind.TCP })
        }
}
