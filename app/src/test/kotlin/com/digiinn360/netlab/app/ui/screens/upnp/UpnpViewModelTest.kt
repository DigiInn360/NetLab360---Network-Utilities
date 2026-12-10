package com.digiinn360.netlab.app.ui.screens.upnp

import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.platform.NetworkErrorKind
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.platform.NetworkStatusProvider
import com.digiinn360.netlab.core.domain.UpnpScanUseCase
import com.digiinn360.netlab.core.network.net.LocalNetworkPermissionDeniedException
import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpNoLocalNetworkException
import com.digiinn360.netlab.core.network.upnp.UpnpUpdate
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpnpViewModelTest {
    private val useCase = mockk<UpnpScanUseCase>()
    private lateinit var viewModel: UpnpViewModel

    private val router =
        UpnpDevice(
            id = "uuid:router",
            ipAddress = "192.168.1.1",
            friendlyName = "Gateway",
            category = UpnpCategory.ROUTER,
            portMappingAvailable = true,
        )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = UpnpViewModel(useCase)
    }

    @AfterEach
    fun tearDown() =
        runBlocking {
            viewModel.viewModelScope.coroutineContext.job
                .cancelAndJoin()
            Dispatchers.resetMain()
        }

    @Test
    fun `starts idle`() {
        assertEquals(UpnpScanPhase.IDLE, viewModel.uiState.value.phase)
    }

    @Test
    fun `a completed scan lists devices, groups them and flags port-mapping routers`() {
        every { useCase(any()) } returns
            flowOf(
                UpnpUpdate.DeviceUpdated(router.copy(friendlyName = null), isNew = true),
                UpnpUpdate.DeviceUpdated(router, isNew = false),
                UpnpUpdate.ScanComplete(totalFound = 1),
            )

        viewModel.startScan()

        val state = viewModel.uiState.value
        assertEquals(UpnpScanPhase.DONE, state.phase)
        assertEquals(listOf(router), state.devices)
        assertEquals(
            UpnpCategory.ROUTER,
            state.summary.groups
                .single()
                .category,
        )
        assertEquals(listOf(router), state.summary.portMappingRouters)
    }

    @Test
    fun `a scan with no answers ends DONE and empty`() {
        every { useCase(any()) } returns flowOf(UpnpUpdate.ScanComplete(totalFound = 0))

        viewModel.startScan()

        assertEquals(UpnpScanPhase.DONE, viewModel.uiState.value.phase)
        assertEquals(UpnpPanel.EMPTY, panelFor(viewModel.uiState.value))
    }

    @Test
    fun `a failure becomes a typed error and Retry starts again`() {
        every { useCase(any()) } returns flow { throw UpnpNoLocalNetworkException() }

        viewModel.startScan()
        assertEquals(UpnpScanPhase.ERROR, viewModel.uiState.value.phase)
        assertEquals(UpnpScanFailure.NO_LOCAL_NETWORK, viewModel.uiState.value.failure)

        every { useCase(any()) } returns flowOf(UpnpUpdate.ScanComplete(totalFound = 0))
        viewModel.retry()

        assertEquals(UpnpScanPhase.DONE, viewModel.uiState.value.phase)
        verify(exactly = 2) { useCase(any()) }
    }

    @Test
    fun `permission denial is reported for the network banner`() {
        val denied = LocalNetworkPermissionDeniedException(SecurityException("denied"))
        every { useCase(any()) } returns flow { throw denied }

        viewModel.startScan()

        assertEquals(UpnpScanFailure.PERMISSION_DENIED, viewModel.uiState.value.failure)
        assertEquals(NetworkErrorKind.LOCAL_NETWORK_PERMISSION_DENIED, viewModel.uiState.value.networkErrorKind)
    }

    @Test
    fun `Stop keeps the devices heard so far and marks the scan as stopped early`() {
        every { useCase(any()) } returns
            flow {
                emit(UpnpUpdate.DeviceUpdated(router, isNew = true))
                awaitCancellation()
            }

        viewModel.startScan()
        assertTrue(viewModel.uiState.value.isScanning)
        viewModel.stopScan()

        val state = viewModel.uiState.value
        assertEquals(UpnpScanPhase.DONE, state.phase)
        assertTrue(state.stoppedEarly)
        assertEquals(listOf(router), state.devices)
    }

    @Test
    fun `the search query is held in the view model and survives Scan again`() {
        every { useCase(any()) } returns flowOf(UpnpUpdate.ScanComplete(totalFound = 0))

        viewModel.onSearchChange("gateway")
        viewModel.startScan()

        assertEquals("gateway", viewModel.uiState.value.searchQuery)
    }

    @Test
    fun `a finished scan records the wall-clock time for Scanned at`() {
        every { useCase(any()) } returns flowOf(UpnpUpdate.ScanComplete(totalFound = 0))
        viewModel.wallClock = { 1_234L }

        viewModel.startScan()

        assertEquals(1_234L, viewModel.uiState.value.scannedAtMillis)
    }

    @Test
    fun `starting while a scan runs is ignored`() {
        every { useCase(any()) } returns flow { awaitCancellation() }

        viewModel.startScan()
        viewModel.startScan()

        verify(exactly = 1) { useCase(any()) }
    }

    @Test
    fun `a network change stops the scan and clears its results`() {
        val status = MutableStateFlow(NetworkStatus(hasLocalNetwork = true, networkId = "wifi-a"))
        val provider =
            object : NetworkStatusProvider {
                override val status: StateFlow<NetworkStatus> = status
            }
        val updates = MutableSharedFlow<UpnpUpdate>()
        every { useCase(any()) } returns updates
        val vm = UpnpViewModel(useCase, provider)
        try {
            vm.startScan()
            runBlocking { updates.emit(UpnpUpdate.DeviceUpdated(router, isNew = true)) }
            assertEquals(1, vm.uiState.value.devices.size)

            status.value = NetworkStatus(hasLocalNetwork = true, networkId = "wifi-b")

            val state = vm.uiState.value
            assertEquals(UpnpScanPhase.IDLE, state.phase)
            assertTrue(state.devices.isEmpty())
            assertTrue(state.clearedForNetworkChange)
            assertFalse(state.isScanning)
        } finally {
            runBlocking {
                vm.viewModelScope.coroutineContext.job
                    .cancelAndJoin()
            }
        }
    }
}
