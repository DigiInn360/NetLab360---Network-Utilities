package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ErrorCode
import com.digiinn360.netlab.core.network.operation.OperationSession
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingOperation
import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingRepository
import com.digiinn360.netlab.core.network.ping.PingRequest
import com.digiinn360.netlab.core.network.ping.PingStatus
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PingMethodUseCaseTest {
    private val repository: PingRepository = mockk()
    private val packet = PingPacketResult(1, "example.com", 10L, PingStatus.SUCCESS)

    @Test
    fun `tcp method and port reach the repository request`() =
        runTest {
            val sent = slot<PingRequest>()
            every { repository.ping(capture(sent)) } returns flowOf(packet)

            PingUseCase(repository)(PingParams(host = "example.com", method = PingMethod.TCP, port = 22)).toList()

            assertEquals(PingMethod.TCP, sent.captured.method)
            assertEquals(22, sent.captured.port)
            assertNull(sent.captured.url)
        }

    @Test
    fun `non icmp method with default options does not use the legacy icmp call shape`() =
        runTest {
            every { repository.ping(any<PingRequest>()) } returns flowOf(packet)

            PingUseCase(repository)(PingParams(host = "example.com", method = PingMethod.HTTP)).toList()

            verify(exactly = 0) { repository.ping(any<String>(), any(), any()) }
            verify(exactly = 1) { repository.ping(any<PingRequest>()) }
        }

    @Test
    fun `http url input is split into host and url`() =
        runTest {
            val sent = slot<PingRequest>()
            val session: OperationSession = PingOperation.newSession()
            every { repository.ping(capture(sent), session) } returns flowOf(packet)

            PingUseCase(repository)(
                PingParams(host = "  https://Example.com:8443/health ", method = PingMethod.HTTP),
                session,
            ).toList()

            assertEquals("example.com", sent.captured.host)
            assertEquals("https://Example.com:8443/health", sent.captured.url)
            assertEquals(PingMethod.HTTP, sent.captured.method)
        }

    @Test
    fun `http plain host targets https root`() =
        runTest {
            val sent = slot<PingRequest>()
            every { repository.ping(capture(sent)) } returns flowOf(packet)

            PingUseCase(repository)(PingParams(host = "example.com", method = PingMethod.HTTP)).toList()

            assertEquals("https://example.com/", sent.captured.url)
        }

    @Test
    fun `tcp port out of range is a typed validation error`() =
        runTest {
            val result =
                PingUseCase(repository)(
                    PingParams(host = "example.com", method = PingMethod.TCP, port = 70_000),
                ).toList().single()

            val info = (result as PingFlowResult.ValidationError).info
            assertEquals(ErrorCode.PORT_OUT_OF_RANGE, info.code)
            assertEquals(listOf(70_000, 1, 65_535), info.args)
        }

    @Test
    fun `port is ignored for icmp`() =
        runTest {
            every { repository.ping(any<PingRequest>()) } returns flowOf(packet)

            val results =
                PingUseCase(repository)(
                    PingParams(host = "example.com", intervalMs = 2_000, port = 0),
                ).toList()

            assertTrue(results.single() is PingFlowResult.Packet)
        }

    @Test
    fun `unsupported http url is a typed validation error`() =
        runTest {
            val result =
                PingUseCase(repository)(
                    PingParams(host = "ftp://example.com/", method = PingMethod.HTTP),
                ).toList().single()

            assertEquals(ErrorCode.URL_INVALID, (result as PingFlowResult.ValidationError).info.code)
        }

    @Test
    fun `url input is rejected for tcp`() =
        runTest {
            val result =
                PingUseCase(repository)(
                    PingParams(host = "https://example.com/", method = PingMethod.TCP),
                ).toList().single()

            assertEquals(ErrorCode.HOST_INVALID, (result as PingFlowResult.ValidationError).info.code)
        }

    @Test
    fun `continuous ping carries method port and url`() =
        runTest {
            val sent = slot<PingRequest>()
            every { repository.continuousPing(capture(sent)) } returns flowOf(packet)

            ContinuousPingUseCase(repository)(
                ContinuousPingParams(host = "http://example.com/status", method = PingMethod.HTTP),
            ).toList()

            assertEquals(0, sent.captured.count)
            assertEquals(PingMethod.HTTP, sent.captured.method)
            assertEquals("example.com", sent.captured.host)
            assertEquals("http://example.com/status", sent.captured.url)
        }

    @Test
    fun `continuous tcp ping validates the port`() =
        runTest {
            val result =
                ContinuousPingUseCase(repository)(
                    ContinuousPingParams(host = "example.com", method = PingMethod.TCP, port = 0),
                ).toList().single()

            assertEquals(ErrorCode.PORT_OUT_OF_RANGE, (result as PingFlowResult.ValidationError).info.code)
        }

    @Test
    fun `payload and ttl are not checked for tcp or http`() =
        runTest {
            every { repository.ping(any<PingRequest>()) } returns flowOf(packet)

            listOf(PingMethod.TCP, PingMethod.HTTP).forEach { method ->
                val result =
                    PingUseCase(repository)(
                        PingParams(host = "example.com", method = method, payloadBytes = 9_999, ttl = 0),
                    ).toList().single()
                assertTrue(result is PingFlowResult.Packet, "$method")
            }
        }

    @Test
    fun `payload and ttl are still checked for icmp`() =
        runTest {
            val payload = PingUseCase(repository)(PingParams(host = "example.com", payloadBytes = 9_999)).toList().single()
            val ttl = PingUseCase(repository)(PingParams(host = "example.com", ttl = 0)).toList().single()

            assertEquals(ErrorCode.PAYLOAD_OUT_OF_RANGE, (payload as PingFlowResult.ValidationError).info.code)
            assertEquals(ErrorCode.TTL_OUT_OF_RANGE, (ttl as PingFlowResult.ValidationError).info.code)
        }

    @Test
    fun `continuous payload and ttl are not checked for tcp or http`() =
        runTest {
            every { repository.continuousPing(any<PingRequest>()) } returns flowOf(packet)

            listOf(PingMethod.TCP, PingMethod.HTTP).forEach { method ->
                val result =
                    ContinuousPingUseCase(repository)(
                        ContinuousPingParams(host = "example.com", method = method, payloadBytes = -1, ttl = 300),
                    ).toList().single()
                assertTrue(result is PingFlowResult.Packet, "$method")
            }
        }
}
