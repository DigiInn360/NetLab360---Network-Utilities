package com.digiinn360.netlab.app.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.platform.Transport
import com.digiinn360.netlab.app.ui.theme.NetLabTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NetworkStatusBannerTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun internetScope_showsOfflineWarningOnlyWhenInternetIsUnavailable() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = false, hasLocalNetwork = true),
                    scope = NetworkStatusScope.INTERNET,
                )
            }
        }

        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_no_internet))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_internet_unvalidated))
            .assertDoesNotExist()
        composeRule.onNodeWithTag(PERMISSION_CARD_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun internetScope_showsAdvisoryForUnvalidatedInternet() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = true, hasValidatedInternet = false),
                    scope = NetworkStatusScope.INTERNET,
                )
            }
        }

        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_internet_unvalidated))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_no_internet))
            .assertDoesNotExist()
    }

    @Test
    fun localScope_withVpnAndNoLocalNetworkShowsRouteCaveat() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = true, hasLocalNetwork = false, vpnActive = true),
                    scope = NetworkStatusScope.LOCAL_NETWORK,
                )
            }
        }

        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_local_vpn_route_unknown))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.network_banner_no_local)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.network_banner_vpn_info)).assertDoesNotExist()
    }

    @Test
    fun localScope_withoutLocalNetworkOrVpnShowsNoLocalWarning() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = true),
                    scope = NetworkStatusScope.LOCAL_NETWORK,
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.network_banner_no_local)).assertIsDisplayed()
    }

    @Test
    fun localScope_showsVpnInformationWhenLocalNetworkIsAvailable() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = true, hasLocalNetwork = true, vpnActive = true),
                    scope = NetworkStatusScope.LOCAL_NETWORK,
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.network_banner_vpn_info)).assertIsDisplayed()
    }

    @Test
    fun healthyLocalScopeWithoutVpn_hasNoBanner() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = true, hasValidatedInternet = true, hasLocalNetwork = true),
                    scope = NetworkStatusScope.LOCAL_NETWORK,
                )
            }
        }

        composeRule.onNodeWithTag(STATUS_BANNER_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun healthyInternetScope_hasNoBanner() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status =
                        NetworkStatus(
                            hasInternet = true,
                            hasValidatedInternet = true,
                            hasLocalNetwork = true,
                        ),
                    scope = NetworkStatusScope.INTERNET,
                )
            }
        }

        composeRule.onNodeWithTag(STATUS_BANNER_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun anyNetworkScope_doesNotWarnWhenVpnIsActive() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = false, hasLocalNetwork = false, vpnActive = true),
                    scope = NetworkStatusScope.ANY_NETWORK,
                )
            }
        }

        composeRule.onNodeWithTag(STATUS_BANNER_TEST_TAG).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.network_banner_no_network)).assertDoesNotExist()
    }

    @Test
    fun anyNetworkScope_unknownTransportShowsAdvisoryInsteadOfNoNetworkError() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(transport = Transport.OTHER),
                    scope = NetworkStatusScope.ANY_NETWORK,
                )
            }
        }

        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_route_unknown))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_no_network))
            .assertDoesNotExist()
    }

    @Test
    fun anyNetworkScope_fullyEmptyStatusShowsDefinitiveOfflineMessage() {
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(),
                    scope = NetworkStatusScope.ANY_NETWORK,
                )
            }
        }

        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_no_network))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.network_banner_route_unknown))
            .assertDoesNotExist()
    }

    @Test
    fun permissionError_showsLocalizedGrantActionAndInvokesIt() {
        var grants = 0
        composeRule.setContent {
            NetLabTheme {
                NetworkStatusBanner(
                    status = NetworkStatus(hasInternet = true, hasLocalNetwork = true),
                    scope = NetworkStatusScope.LOCAL_NETWORK,
                    permissionDenied = true,
                    onGrantPermission = { grants++ },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.network_error_local_permission)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.network_action_grant_permission)).performClick()
        composeRule.runOnIdle { assertEquals(1, grants) }
    }
}
