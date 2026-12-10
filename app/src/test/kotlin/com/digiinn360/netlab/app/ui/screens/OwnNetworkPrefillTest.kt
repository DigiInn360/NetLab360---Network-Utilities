package com.digiinn360.netlab.app.ui.screens

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.data.RecentHostsRepository
import com.digiinn360.netlab.app.data.ToolSessionMemory
import com.digiinn360.netlab.app.platform.LinkInfo
import com.digiinn360.netlab.app.platform.LinkInfoProvider
import com.digiinn360.netlab.app.ui.screens.portscan.PortScanUiState
import com.digiinn360.netlab.app.ui.screens.portscan.PortScanViewModel
import com.digiinn360.netlab.app.ui.screens.subnet.SubnetCalculatorViewModel
import com.digiinn360.netlab.app.ui.screens.topology.TOPOLOGY_SESSION_KEY
import com.digiinn360.netlab.app.ui.screens.topology.TopologyDiscoveryViewModel
import com.digiinn360.netlab.app.ui.screens.topology.TopologySessionSnapshot
import com.digiinn360.netlab.app.ui.screens.topology.TopologyUiState
import com.digiinn360.netlab.app.ui.screens.wol.WakeOnLanViewModel
import com.digiinn360.netlab.core.domain.PortScanUseCase
import com.digiinn360.netlab.core.domain.SubnetCalculatorUseCase
import com.digiinn360.netlab.core.domain.TopologyDiscoveryUseCase
import com.digiinn360.netlab.core.domain.WakeOnLanUseCase
import com.digiinn360.netlab.core.network.NetworkResult
import com.digiinn360.netlab.core.network.subnet.SubnetInfo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** Tools that start from the user's own network fill their first field from it, and nothing else. */
@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("Own-network prefill")
class OwnNetworkPrefillTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val viewModels = mutableListOf<ViewModel>()

    private val wifi =
        LinkInfo(
            cidr = "192.168.1.0/24",
            gatewayIp = "192.168.1.1",
            dnsServers = emptyList(),
            interfaceName = "wlan0",
            isWifi = true,
            isVpnActive = false,
            localIp = "192.168.1.23",
        )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() =
        runBlocking {
            viewModels.forEach {
                it.viewModelScope.coroutineContext.job
                    .cancelAndJoin()
            }
            viewModels.clear()
            Dispatchers.resetMain()
        }

    private fun provider(link: LinkInfo? = wifi): LinkInfoProvider =
        mockk {
            every { getLinkInfo() } returns link
            every { localNetworkPermissionAllowed() } returns true
        }

    private fun <T : ViewModel> T.tracked(): T = also(viewModels::add)

    private suspend fun <T> StateFlow<T>.await(matches: (T) -> Boolean): T = withContext(Dispatchers.Default) { withTimeout(2_000) { first(matches) } }

    /** Lets an IO lookup that should change nothing finish before asserting that it did not. */
    private suspend fun settle() = withContext(Dispatchers.Default) { delay(150) }

    @Nested
    @DisplayName("Subnet Calculator")
    inner class Subnet {
        private val useCase =
            mockk<SubnetCalculatorUseCase>().also { subnetUseCase ->
                every { subnetUseCase.cidrInputError(any()) } returns null
                every { subnetUseCase.rangeOrderError(any(), any()) } returns null
                coEvery { subnetUseCase(any()) } returns NetworkResult.Success(mockk<SubnetInfo>(relaxed = true))
            }

        @Test
        fun `empty form starts from this device's address and calculates it`() =
            runTest {
                val vm = SubnetCalculatorViewModel(useCase, linkInfoProvider = provider()).tracked()

                val state = vm.uiState.await { it.result != null }

                assertEquals("192.168.1.23/24", state.input)
                assertTrue(state.isOwnNetwork)
                coVerify(exactly = 1) { useCase("192.168.1.23/24") }
            }

        @Test
        fun `editing the input clears the your-network label`() =
            runTest {
                val vm = SubnetCalculatorViewModel(useCase, linkInfoProvider = provider()).tracked()
                vm.uiState.await { it.isOwnNetwork }

                vm.onInputChange("10.0.0.0/8")

                assertFalse(vm.uiState.value.isOwnNetwork)
            }

        @Test
        fun `saved input is kept`() =
            runTest {
                val vm =
                    SubnetCalculatorViewModel(
                        useCase,
                        savedStateHandle = SavedStateHandle(mapOf("subnetInput" to "")),
                        linkInfoProvider = provider(),
                    ).tracked()
                settle()

                assertEquals("", vm.uiState.value.input)
                assertFalse(vm.uiState.value.isOwnNetwork)
            }

        @Test
        fun `no link leaves the form empty`() =
            runTest {
                val vm = SubnetCalculatorViewModel(useCase, linkInfoProvider = provider(link = null)).tracked()
                settle()

                assertEquals("", vm.uiState.value.input)
                assertNull(vm.uiState.value.result)
            }
    }

    @Nested
    @DisplayName("Wake-on-LAN")
    inner class WakeOnLan {
        @Test
        fun `default broadcast becomes this network's directed broadcast`() =
            runTest {
                val vm = WakeOnLanViewModel(mockk<WakeOnLanUseCase>(), linkInfoProvider = provider()).tracked()

                assertEquals("192.168.1.255", vm.broadcastAddress.await { it != WakeOnLanViewModel.DEFAULT_BROADCAST })
                assertTrue(vm.broadcastFromNetwork.value)
            }

        @Test
        fun `editing the broadcast clears the your-network hint`() =
            runTest {
                val vm = WakeOnLanViewModel(mockk<WakeOnLanUseCase>(), linkInfoProvider = provider()).tracked()
                vm.broadcastFromNetwork.await { it }

                vm.onBroadcastAddressChange("10.0.0.255")

                assertFalse(vm.broadcastFromNetwork.value)
            }

        @Test
        fun `saved broadcast is kept`() =
            runTest {
                val vm =
                    WakeOnLanViewModel(
                        mockk<WakeOnLanUseCase>(),
                        savedStateHandle = SavedStateHandle(mapOf("wolBroadcastAddress" to "255.255.255.255")),
                        linkInfoProvider = provider(),
                    ).tracked()
                settle()

                assertEquals(WakeOnLanViewModel.DEFAULT_BROADCAST, vm.broadcastAddress.value)
                assertFalse(vm.broadcastFromNetwork.value)
            }

        @Test
        fun `unknown network keeps the global broadcast`() =
            runTest {
                val vm = WakeOnLanViewModel(mockk<WakeOnLanUseCase>(), linkInfoProvider = provider(link = null)).tracked()
                settle()

                assertEquals(WakeOnLanViewModel.DEFAULT_BROADCAST, vm.broadcastAddress.value)
                assertFalse(vm.broadcastFromNetwork.value)
            }

        @Test
        fun `a point-to-point link keeps the global broadcast`() =
            runTest {
                val vm =
                    WakeOnLanViewModel(
                        mockk<WakeOnLanUseCase>(),
                        linkInfoProvider = provider(wifi.copy(cidr = "10.0.0.0/31")),
                    ).tracked()
                settle()

                assertEquals(WakeOnLanViewModel.DEFAULT_BROADCAST, vm.broadcastAddress.value)
            }
    }

    @Nested
    @DisplayName("Port Scanner")
    inner class Ports {
        private val useCase = mockk<PortScanUseCase>()
        private val dataStore =
            mockk<DataStore<Preferences>> {
                every { data } returns flowOf(emptyPreferences())
            }
        private val recents =
            mockk<RecentHostsRepository>(relaxed = true) {
                every { getRecents(any()) } returns flowOf(emptyList())
            }

        @Test
        fun `empty host starts from the router and does not scan`() =
            runTest {
                val vm = PortScanViewModel(useCase, dataStore, recents, linkInfoProvider = provider()).tracked()

                assertEquals("192.168.1.1", vm.host.await { it.isNotEmpty() })
                assertTrue(vm.uiState.value is PortScanUiState.Idle)
                verify(exactly = 0) { useCase.newSession(any()) }
            }

        @Test
        fun `handed-off host is kept`() =
            runTest {
                val vm =
                    PortScanViewModel(
                        useCase,
                        dataStore,
                        recents,
                        savedStateHandle = SavedStateHandle(mapOf("host" to "10.0.0.5")),
                        linkInfoProvider = provider(),
                    ).tracked()
                settle()

                assertEquals("10.0.0.5", vm.host.value)
            }

        @Test
        fun `restored blank host is kept`() =
            runTest {
                val vm =
                    PortScanViewModel(
                        useCase,
                        dataStore,
                        recents,
                        savedStateHandle = SavedStateHandle(mapOf("portsHandoffConsumed" to true, "editedHost" to "")),
                        linkInfoProvider = provider(),
                    ).tracked()
                settle()

                assertEquals("", vm.host.value)
            }

        @Test
        fun `typing before the lookup finishes wins`() =
            runTest {
                val slowProvider =
                    mockk<LinkInfoProvider> {
                        every { getLinkInfo() } answers {
                            Thread.sleep(100)
                            wifi
                        }
                    }
                val vm = PortScanViewModel(useCase, dataStore, recents, linkInfoProvider = slowProvider).tracked()
                vm.onHostChange("example.com")
                settle()

                assertEquals("example.com", vm.host.value)
            }
    }

    @Nested
    @DisplayName("Network Topology")
    inner class Topology {
        private val useCase = mockk<TopologyDiscoveryUseCase>()
        private val recents =
            mockk<RecentHostsRepository>(relaxed = true) {
                every { getRecents(any()) } returns flowOf(emptyList())
            }

        @Test
        fun `fresh visit suggests the router as the seed and does not discover`() =
            runTest {
                val vm = TopologyDiscoveryViewModel(useCase, recents, linkInfoProvider = provider()).tracked()

                assertEquals("192.168.1.1", vm.suggestedSeed.await { it != null })
                assertTrue(vm.uiState.value is TopologyUiState.Idle)
                verify(exactly = 0) { useCase.invoke(any(), any()) }
            }

        @Test
        fun `a restored visit gets no suggestion`() =
            runTest {
                val memory = ToolSessionMemory()
                memory.put(TOPOLOGY_SESSION_KEY, TopologySessionSnapshot(seed = "10.0.0.1", state = TopologyUiState.Idle))
                val vm =
                    TopologyDiscoveryViewModel(
                        useCase,
                        recents,
                        sessionMemory = memory,
                        linkInfoProvider = provider(),
                    ).tracked()
                settle()

                assertEquals("10.0.0.1", vm.restoredSeed)
                assertNull(vm.suggestedSeed.value)
            }
    }
}
