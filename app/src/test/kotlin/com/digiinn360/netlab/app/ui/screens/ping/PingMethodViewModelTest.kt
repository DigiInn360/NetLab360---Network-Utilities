package com.digiinn360.netlab.app.ui.screens.ping

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.data.AppPreferenceKeys
import com.digiinn360.netlab.app.data.RecentHostsRepository
import com.digiinn360.netlab.app.data.ToolSessionMemory
import com.digiinn360.netlab.core.domain.ContinuousPingUseCase
import com.digiinn360.netlab.core.domain.PingFlowResult
import com.digiinn360.netlab.core.domain.PingUseCase
import com.digiinn360.netlab.core.network.ping.PingEngineKind
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingStats
import com.digiinn360.netlab.core.network.ping.PingStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("Ping method (ICMP / TCP / HTTP)")
class PingMethodViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var pingUseCase: PingUseCase
    private lateinit var continuousPingUseCase: ContinuousPingUseCase
    private lateinit var recentHostsRepository: RecentHostsRepository
    private lateinit var memory: ToolSessionMemory
    private val created = mutableListOf<PingViewModel>()

    private val tcpPacket =
        PingPacketResult(
            sequence = 1,
            host = "example.com",
            rtTimeMs = 20L,
            status = PingStatus.SUCCESS,
            engine = PingEngineKind.TCP,
        )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        pingUseCase = mockk()
        continuousPingUseCase = mockk()
        recentHostsRepository =
            mockk(relaxed = true) {
                every { getRecents(any()) } returns flowOf(emptyList())
            }
        memory = ToolSessionMemory()
    }

    @AfterEach
    fun tearDown() =
        runBlocking {
            created.forEach {
                it.viewModelScope.coroutineContext.job
                    .cancelAndJoin()
            }
            Dispatchers.resetMain()
        }

    private fun newViewModel(handle: SavedStateHandle = SavedStateHandle()): PingViewModel {
        val dataStore: DataStore<Preferences> = mockk { every { data } returns flowOf(emptyPreferences()) }
        return PingViewModel(
            pingUseCase = pingUseCase,
            continuousPingUseCase = continuousPingUseCase,
            dataStore = dataStore,
            recentHostsRepository = recentHostsRepository,
            savedStateHandle = handle,
            sessionMemory = memory,
        ).also(created::add)
    }

    private fun leave(viewModel: PingViewModel) {
        ViewModelStore().apply {
            put("ping", viewModel)
            clear()
        }
    }

    @Test
    fun `defaults to ICMP with port 443`() {
        val viewModel = newViewModel()

        assertEquals(PingMethod.ICMP, viewModel.method.value)
        assertEquals("443", viewModel.portText.value)
    }

    @Test
    fun `tcp method and port are passed to the use case`() =
        runTest {
            coEvery { pingUseCase(any(), any()) } returns flowOf(PingFlowResult.Packet(tcpPacket))
            val viewModel = newViewModel()
            viewModel.onHostChange("example.com")
            viewModel.onMethodChange(PingMethod.TCP)
            viewModel.onPortChange("22")

            viewModel.startPing()

            coVerify(exactly = 1) {
                pingUseCase(match { it.method == PingMethod.TCP && it.port == 22 && it.host == "example.com" }, any())
            }
        }

    @Test
    fun `http keeps the typed url and remembers only its host`() =
        runTest {
            coEvery { pingUseCase(any(), any()) } returns
                flowOf(PingFlowResult.Packet(tcpPacket.copy(engine = PingEngineKind.HTTP, httpStatus = 200)))
            val viewModel = newViewModel()
            viewModel.onMethodChange(PingMethod.HTTP)
            viewModel.onHostChange(" https://example.com/health ")

            viewModel.startPing()

            coVerify(exactly = 1) {
                pingUseCase(
                    match { it.method == PingMethod.HTTP && it.host == "https://example.com/health" },
                    any(),
                )
            }
            coVerify { recentHostsRepository.addRecent(AppPreferenceKeys.RECENT_PING_HOSTS, "example.com") }
            val finished = viewModel.uiState.first { it is PingUiState.Finished } as PingUiState.Finished
            assertEquals("example.com", finished.result.host)
            assertEquals(PingEngineKind.HTTP, finished.result.engine)
        }

    @Test
    fun `continuous ping carries the method and port`() =
        runTest {
            coEvery { continuousPingUseCase(any(), any()) } returns flowOf(PingFlowResult.Packet(tcpPacket))
            val viewModel = newViewModel()
            viewModel.sessionLogFileFactory = { java.io.File.createTempFile("ping_method_", ".csv") }
            viewModel.onHostChange("example.com")
            viewModel.onMethodChange(PingMethod.TCP)
            viewModel.onPortChange("8080")
            viewModel.onToggleContinuous(true)

            viewModel.startPing()

            coVerify(exactly = 1) {
                continuousPingUseCase(match { it.method == PingMethod.TCP && it.port == 8080 }, any())
            }
        }

    @Test
    fun `port text keeps digits only and at most five`() {
        val viewModel = newViewModel()

        viewModel.onPortChange("8a0-8 0123")

        assertEquals("80801", viewModel.portText.value)
    }

    @Test
    fun `method cannot change while a run is in progress`() =
        runTest {
            coEvery { pingUseCase(any(), any()) } returns
                kotlinx.coroutines.flow.flow {
                    emit(PingFlowResult.Packet(tcpPacket))
                    kotlinx.coroutines.awaitCancellation()
                }
            val viewModel = newViewModel()
            viewModel.onHostChange("example.com")
            viewModel.startPing()
            assertTrue(viewModel.uiState.value is PingUiState.Running)

            viewModel.onMethodChange(PingMethod.HTTP)
            viewModel.onPortChange("80")

            assertEquals(PingMethod.ICMP, viewModel.method.value)
            assertEquals("443", viewModel.portText.value)
            viewModel.onStop()
        }

    @Test
    fun `method and port are kept after leaving and returning`() {
        val first = newViewModel()
        first.onMethodChange(PingMethod.TCP)
        first.onPortChange("22")
        leave(first)

        val returned = newViewModel()

        assertEquals(PingMethod.TCP, returned.method.value)
        assertEquals("22", returned.portText.value)
    }

    @Test
    fun `saved state wins after process death`() {
        memory.put(METHOD_SESSION_KEY, PingMethodSnapshot(PingMethod.TCP, "22"))

        val restored = newViewModel(SavedStateHandle(mapOf(METHOD_KEY to "HTTP", PORT_KEY to "8443")))

        assertEquals(PingMethod.HTTP, restored.method.value)
        assertEquals("8443", restored.portText.value)
    }

    @Test
    fun `unknown saved method falls back to ICMP`() {
        val restored = newViewModel(SavedStateHandle(mapOf(METHOD_KEY to "SCTP")))

        assertEquals(PingMethod.ICMP, restored.method.value)
    }

    @Test
    fun `target host follows the method`() {
        assertEquals("example.com", pingTargetHost("https://example.com/x", PingMethod.HTTP))
        assertNull(pingTargetHost("https://example.com/x", PingMethod.TCP))
        assertEquals("example.com", pingTargetHost("Example.com", PingMethod.ICMP))
    }

    @Test
    fun `port validation`() {
        assertEquals(443, pingPortOrNull("443"))
        assertNull(pingPortOrNull("0"))
        assertNull(pingPortOrNull("65536"))
        assertNull(pingPortOrNull(""))
        assertTrue(pingPortInvalid("70000"))
        assertFalse(pingPortInvalid(""))
    }

    @Test
    fun `engine kind maps back to its method`() {
        assertEquals(PingMethod.ICMP, PingEngineKind.REACHABILITY.pingMethod())
        assertEquals(PingMethod.TCP, PingEngineKind.TCP.pingMethod())
        assertEquals(PingMethod.HTTP, PingEngineKind.HTTP.pingMethod())
    }

    @Test
    fun `unreachable verdict advice follows the method`() {
        val silent = PingStats(sent = 4, received = 0, lossPercent = 100f, minMs = 0, maxMs = 0, avgMs = 0.0, jitterMs = 0.0)

        assertEquals(R.string.ping_method_icmp_verdict_unreachable_advice, pingVerdict(silent, false)?.advice)
        assertEquals(
            R.string.ping_method_tcp_verdict_unreachable_advice,
            pingVerdict(silent, false, PingMethod.TCP)?.advice,
        )
        assertEquals(
            R.string.ping_method_http_verdict_unreachable_advice,
            pingVerdict(silent, false, PingMethod.HTTP)?.advice,
        )
        assertEquals(PingVerdictLevel.UNREACHABLE, pingVerdict(silent, false, PingMethod.TCP)?.level)
    }

    @Test
    fun `raw output names the tcp port and http status`() {
        val tcp =
            PingResultBuilder(
                payloadBytes = { 56 },
                ttl = { 64 },
                observedEngine = { null },
                port = { 22 },
            ).build("example.com", listOf(tcpPacket.copy(fromIp = "192.0.2.1")))
        assertTrue(tcp.rawOutput.startsWith("PING example.com (192.0.2.1): engine TCP connect, port 22"))
        val result =
            PingResultBuilder(
                payloadBytes = { 56 },
                ttl = { 64 },
                observedEngine = { null },
            ).build(
                "example.com",
                listOf(tcpPacket.copy(engine = PingEngineKind.HTTP, httpStatus = 301)),
            )
        assertTrue(result.rawOutput.contains("time=20 ms status=301"))
        assertTrue(result.rawOutput.contains("engine HTTP"))
    }

    @Test
    fun `run settings are captured at start, not when the result is built`() =
        runTest {
            coEvery { pingUseCase(any(), any()) } returns flowOf(PingFlowResult.Packet(tcpPacket))
            val viewModel = newViewModel()
            viewModel.onHostChange("example.com")
            viewModel.onMethodChange(PingMethod.TCP)
            viewModel.onPortChange("22")

            viewModel.startPing()
            viewModel.onPortChange("8080")

            val finished = viewModel.uiState.first { it is PingUiState.Finished } as PingUiState.Finished
            assertEquals(PingMethod.TCP, finished.config?.method)
            assertEquals(22, finished.config?.port)
            assertNull(finished.config?.url)
            assertTrue(
                finished.result.rawOutput
                    .lines()
                    .first()
                    .endsWith("engine TCP connect, port 22"),
            )
        }

    @Test
    fun `pasted host and port fill both fields for tcp`() {
        val viewModel = newViewModel()
        viewModel.onMethodChange(PingMethod.TCP)

        viewModel.onHostChange("example.com:8443")

        assertEquals("example.com", viewModel.host.value)
        assertEquals("8443", viewModel.portText.value)
    }

    @Test
    fun `pasted bracketed ipv6 and port fill both fields for tcp`() {
        val viewModel = newViewModel()
        viewModel.onMethodChange(PingMethod.TCP)

        viewModel.onHostChange("[2001:db8::1]:22")

        assertEquals("2001:db8::1", viewModel.host.value)
        assertEquals("22", viewModel.portText.value)
    }

    @Test
    fun `host and port are not split for icmp`() {
        val viewModel = newViewModel()

        viewModel.onHostChange("example.com:8443")

        assertEquals("example.com:8443", viewModel.host.value)
        assertEquals("443", viewModel.portText.value)
    }

    @Test
    fun `typed tcp host and port are split when the run starts`() =
        runTest {
            coEvery { pingUseCase(any(), any()) } returns flowOf(PingFlowResult.Packet(tcpPacket))
            val viewModel = newViewModel()
            viewModel.onMethodChange(PingMethod.TCP)
            "example.com:22".forEach { viewModel.onHostChange(viewModel.host.value + it) }
            assertEquals("example.com:22", viewModel.host.value)

            viewModel.startPing()

            assertEquals("example.com", viewModel.host.value)
            coVerify(exactly = 1) {
                pingUseCase(match { it.method == PingMethod.TCP && it.port == 22 && it.host == "example.com" }, any())
            }
        }

    @Test
    fun `applying a suggestion switches method and port and keeps the host`() {
        val viewModel = newViewModel()
        viewModel.onHostChange("example.com")

        viewModel.onApplySuggestion(PingSuggestion(PingMethod.TCP, 443, "example.com"))

        assertEquals(PingMethod.TCP, viewModel.method.value)
        assertEquals("443", viewModel.portText.value)
        assertEquals("example.com", viewModel.host.value)
    }

    @Test
    fun `http raw header names the method and url`() {
        val result =
            PingResultBuilder(
                payloadBytes = { 56 },
                ttl = { 64 },
                observedEngine = { null },
            ).build(
                "example.com",
                listOf(tcpPacket.copy(engine = PingEngineKind.HTTP, httpStatus = 200, httpMethod = "GET")),
                config = PingRunConfig(PingMethod.HTTP, url = "https://example.com/health"),
            )
        assertTrue(
            result.rawOutput.startsWith("PING example.com: engine HTTP GET https://example.com/health"),
            result.rawOutput,
        )
    }

    @Test
    fun `raw output shows sub-millisecond times with decimals`() {
        val result =
            PingResultBuilder(
                payloadBytes = { 56 },
                ttl = { 64 },
                observedEngine = { null },
            ).build("example.com", listOf(tcpPacket.copy(rtTimeMs = 0L, rtTimeMicros = 412)))
        assertTrue(result.rawOutput.contains("time=0.412 ms"), result.rawOutput)
    }
}
