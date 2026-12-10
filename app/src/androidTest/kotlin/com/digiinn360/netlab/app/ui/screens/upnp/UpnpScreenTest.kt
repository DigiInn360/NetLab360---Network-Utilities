package com.digiinn360.netlab.app.ui.screens.upnp

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.ui.theme.NetLabTheme
import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpDescriptionStatus
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Covers the UPnP Scanner's idle teaching state, Scan wiring, results, port-mapping warning, empty state. */
@RunWith(AndroidJUnit4::class)
class UpnpScreenTest {
    @get:Rule
    val permissionRule: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            GrantPermissionRule.grant(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            GrantPermissionRule.grant()
        }

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val router =
        UpnpDevice(
            id = "uuid:router",
            ipAddress = "192.168.1.1",
            port = 5000,
            friendlyName = "Home Gateway",
            manufacturer = "ExampleCorp",
            modelName = "XR-500",
            deviceType = "urn:schemas-upnp-org:device:InternetGatewayDevice:1",
            category = UpnpCategory.ROUTER,
            services = listOf(UpnpService("urn:schemas-upnp-org:service:WANIPConnection:1")),
            descriptionStatus = UpnpDescriptionStatus.LOADED,
            portMappingAvailable = true,
        )

    @Before
    fun pauseAnimationClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun idle_teachesAndScanStarts() {
        val viewModel = fakeViewModel(UpnpUiState())
        composeRule.setContent { NetLabTheme { UpnpScreen(viewModel = viewModel) } }
        composeRule.mainClock.advanceTimeBy(1_000L)

        composeRule.onNodeWithText(context.getString(R.string.upnp_idle_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.upnp_scan_button)).performClick()

        verify { viewModel.startScan(any()) }
    }

    @Test
    fun results_showRouterWarningAndCategory() {
        val state = startingUpnpScan(6_000L).withDevice(router).completed(truncated = false)
        composeRule.setContent { NetLabTheme { UpnpScreen(viewModel = fakeViewModel(state)) } }
        composeRule.mainClock.advanceTimeBy(1_000L)

        composeRule
            .onNodeWithText(context.getString(R.string.upnp_port_mapping_title))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.upnp_category_router))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun empty_explainsReasonsAndOffersScanAgain() {
        val viewModel = fakeViewModel(startingUpnpScan(6_000L).completed(truncated = false))
        composeRule.setContent { NetLabTheme { UpnpScreen(viewModel = viewModel) } }
        composeRule.mainClock.advanceTimeBy(1_000L)

        composeRule.onNodeWithText(context.getString(R.string.upnp_empty_title)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.upnp_scan_again)).performScrollTo().performClick()

        verify { viewModel.retry() }
    }

    private fun fakeViewModel(state: UpnpUiState): UpnpViewModel {
        val viewModel = mockk<UpnpViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.networkStatus } returns
            MutableStateFlow(NetworkStatus(hasInternet = true, hasLocalNetwork = true))
        return viewModel
    }
}
