package com.digiinn360.netlab.app.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.platform.LinkInfo
import com.digiinn360.netlab.app.platform.LinkInfoProvider
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.platform.NetworkStatusProvider
import com.digiinn360.netlab.app.platform.Transport
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val status = MutableStateFlow(NetworkStatus(hasInternet = true, hasLocalNetwork = true, transport = Transport.WIFI))

    @Volatile
    private var link: LinkInfo? =
        LinkInfo(
            cidr = "192.168.1.0/24",
            gatewayIp = "192.168.1.1",
            dnsServers = emptyList(),
            interfaceName = "wlan0",
            isWifi = true,
            isVpnActive = false,
            localIp = "192.168.1.23",
        )
    private lateinit var viewModel: HomeViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val provider = mockk<LinkInfoProvider> { every { getLinkInfo() } answers { link } }
        val statusProvider =
            object : NetworkStatusProvider {
                override val status: StateFlow<NetworkStatus> = this@HomeViewModelTest.status
            }
        viewModel = HomeViewModel(provider, statusProvider)
    }

    @AfterEach
    fun tearDown() =
        runBlocking {
            viewModel.viewModelScope.coroutineContext.job
                .cancelAndJoin()
            Dispatchers.resetMain()
        }

    private suspend fun awaitSummary(matches: (HomeNetworkSummary) -> Boolean): HomeNetworkSummary =
        withContext(Dispatchers.Default) {
            withTimeout(2_000) {
                (viewModel.network.first { it is HomeNetworkState.Ready && matches(it.summary) } as HomeNetworkState.Ready)
                    .summary
            }
        }

    @Test
    fun `starts loading, then shows the current wifi network`() =
        runTest {
            assertEquals(HomeNetworkState.Loading, viewModel.network.value)
            val collector = backgroundScope.launch { viewModel.network.collect {} }

            val summary = awaitSummary { true }

            assertEquals(HomeConnectionKind.WIFI, summary.kind)
            assertEquals("192.168.1.23", summary.localIp)
            collector.cancel()
        }

    @Test
    fun `a connectivity change is read again`() =
        runTest {
            val collector = backgroundScope.launch { viewModel.network.collect {} }
            awaitSummary { it.kind == HomeConnectionKind.WIFI }

            link = null
            status.value = NetworkStatus()

            assertEquals(HomeConnectionKind.OFFLINE, awaitSummary { it.kind == HomeConnectionKind.OFFLINE }.kind)
            collector.cancel()
        }

    @Test
    fun `refresh picks up a new address without a connectivity change`() =
        runTest {
            val collector = backgroundScope.launch { viewModel.network.collect {} }
            awaitSummary { it.localIp == "192.168.1.23" }

            link = link?.copy(localIp = "192.168.1.42")
            viewModel.refresh()

            assertEquals("192.168.1.42", awaitSummary { it.localIp == "192.168.1.42" }.localIp)
            collector.cancel()
        }
}
