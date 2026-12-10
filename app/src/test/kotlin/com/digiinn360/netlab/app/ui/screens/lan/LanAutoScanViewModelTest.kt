package com.digiinn360.netlab.app.ui.screens.lan

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.data.AppPreferenceKeys
import com.digiinn360.netlab.app.data.RecentHostsRepository
import com.digiinn360.netlab.app.platform.LinkInfo
import com.digiinn360.netlab.app.platform.LinkInfoProvider
import com.digiinn360.netlab.core.domain.LanScanFlowResult
import com.digiinn360.netlab.core.domain.LanScanUseCase
import com.digiinn360.netlab.core.network.lan.LanScanSummary
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The LAN scanner starts scanning the user's own network by itself only when everything allows it. */
@OptIn(ExperimentalCoroutinesApi::class)
class LanAutoScanViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val viewModels = mutableListOf<LanScanViewModel>()
    private lateinit var useCase: LanScanUseCase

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
        useCase = mockk()
        every { useCase(any(), any()) } returns
            flowOf(LanScanFlowResult.ScanComplete(LanScanSummary("192.168.1.0/24", 0, 0, 0, emptyList())))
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

    private fun viewModel(
        link: LinkInfo? = wifi,
        permissionAllowed: Boolean = true,
        prefs: Preferences = emptyPreferences(),
        savedState: SavedStateHandle = SavedStateHandle(),
        detectionGate: CountDownLatch? = null,
    ): LanScanViewModel {
        val provider =
            mockk<LinkInfoProvider> {
                every { getLinkInfo() } answers {
                    detectionGate?.await(2, TimeUnit.SECONDS)
                    link
                }
                every { localNetworkPermissionAllowed() } returns permissionAllowed
            }
        val dataStore =
            mockk<DataStore<Preferences>> {
                every { data } returns flowOf(prefs)
            }
        val recents =
            mockk<RecentHostsRepository>(relaxed = true) {
                every { getRecents(any()) } returns flowOf(emptyList())
            }
        return LanScanViewModel(useCase, dataStore, recents, provider, savedStateHandle = savedState)
            .also(viewModels::add)
    }

    private suspend fun LanScanViewModel.awaitDecision() =
        withContext(Dispatchers.Default) {
            withTimeout(2_000) { while (!isAutoScanDecided) delay(5) }
        }

    private suspend fun LanScanViewModel.awaitDetection() =
        withContext(Dispatchers.Default) {
            withTimeout(2_000) { subnet.first { it.isNotBlank() } }
            withTimeout(2_000) { isSubnetLoading.first { !it } }
        }

    @Test
    fun `detected wifi network is scanned once the permission request has finished`() =
        runTest {
            val vm = viewModel()
            vm.awaitDetection()
            vm.onLocalNetworkAccessResolved()

            withContext(Dispatchers.Default) {
                withTimeout(2_000) { vm.uiState.first { it is LanScanUiState.Finished } }
            }
            assertEquals("192.168.1.0/24", vm.subnet.value)
            verify(exactly = 1) { useCase(match { it.subnet == "192.168.1.0/24" }, any()) }
        }

    @Test
    fun `ethernet network is scanned too`() =
        runTest {
            val vm = viewModel(link = wifi.copy(isWifi = false, isEthernet = true, interfaceName = "eth0"))
            vm.onLocalNetworkAccessResolved()

            withContext(Dispatchers.Default) {
                withTimeout(2_000) { vm.uiState.first { it is LanScanUiState.Finished } }
            }
            verify(exactly = 1) { useCase(any(), any()) }
        }

    @Test
    fun `nothing starts while the permission request is still pending`() =
        runTest {
            val vm = viewModel()
            vm.awaitDetection()
            withContext(Dispatchers.Default) { delay(100) }

            assertFalse(vm.isAutoScanDecided)
            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `denied local network permission does not start`() =
        runTest {
            val vm = viewModel(permissionAllowed = false)
            vm.onLocalNetworkAccessResolved()
            vm.awaitDecision()

            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `denying the prompt does not start even where the OS state cannot be read`() =
        runTest {
            val vm = viewModel(permissionAllowed = true)
            vm.onLocalNetworkAccessResolved(allowed = false)
            vm.awaitDecision()

            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `no network link (fallback subnet) does not start`() =
        runTest {
            val vm = viewModel(link = null)
            vm.onLocalNetworkAccessResolved()
            vm.awaitDecision()

            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `active vpn does not start`() =
        runTest {
            val vm = viewModel(link = wifi.copy(isVpnActive = true))
            vm.onLocalNetworkAccessResolved()
            vm.awaitDecision()

            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `mobile data does not start`() =
        runTest {
            val vm = viewModel(link = wifi.copy(isWifi = false, interfaceName = "rmnet0"))
            vm.onLocalNetworkAccessResolved()
            vm.awaitDecision()

            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `setting turned off does not start`() =
        runTest {
            val vm = viewModel(prefs = preferencesOf(AppPreferenceKeys.LAN_AUTO_SCAN to false))
            vm.onLocalNetworkAccessResolved()
            vm.awaitDecision()

            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `restored subnet does not start`() =
        runTest {
            val vm = viewModel(savedState = SavedStateHandle(mapOf("lanSubnet" to "192.168.1.0/24")))
            vm.onLocalNetworkAccessResolved()
            vm.awaitDecision()

            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `typing before detection finishes cancels the automatic scan`() =
        runTest {
            val gate = CountDownLatch(1)
            val vm = viewModel(detectionGate = gate)
            vm.onSubnetChange("10.0.0.0/24")
            gate.countDown()
            vm.onLocalNetworkAccessResolved()
            vm.awaitDecision()

            assertEquals("10.0.0.0/24", vm.subnet.value)
            assertTrue(vm.uiState.value is LanScanUiState.Idle)
            verify(exactly = 0) { useCase(any(), any()) }
        }

    @Test
    fun `the automatic scan is decided only once per view model`() =
        runTest {
            val vm = viewModel()
            vm.onLocalNetworkAccessResolved()
            withContext(Dispatchers.Default) {
                withTimeout(2_000) { vm.uiState.first { it is LanScanUiState.Finished } }
            }
            vm.onClear()
            vm.onLocalNetworkAccessResolved()

            verify(exactly = 1) { useCase(any(), any()) }
        }
}
