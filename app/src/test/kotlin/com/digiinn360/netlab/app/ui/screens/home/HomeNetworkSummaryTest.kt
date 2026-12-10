package com.digiinn360.netlab.app.ui.screens.home

import com.digiinn360.netlab.app.platform.LinkInfo
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.platform.Transport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HomeNetworkSummaryTest {
    private val online = NetworkStatus(hasInternet = true, hasValidatedInternet = true, hasLocalNetwork = true)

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

    @Test
    fun `wifi shows addresses and both actions`() {
        val summary = homeNetworkSummary(online.copy(transport = Transport.WIFI), wifi)

        assertEquals(HomeConnectionKind.WIFI, summary.kind)
        assertEquals("192.168.1.23", summary.localIp)
        assertEquals("192.168.1.1", summary.gatewayIp)
        assertEquals("192.168.1.0/24", summary.cidr)
        assertFalse(summary.isMessageOnly)
        assertTrue(summary.canScanNetwork)
        assertTrue(summary.canPingRouter)
    }

    @Test
    fun `ethernet can be scanned`() {
        val summary = homeNetworkSummary(online, wifi.copy(isWifi = false, isEthernet = true))

        assertEquals(HomeConnectionKind.ETHERNET, summary.kind)
        assertTrue(summary.canScanNetwork)
    }

    @Test
    fun `vpn over wifi is named vpn and keeps the local actions`() {
        val summary = homeNetworkSummary(online.copy(vpnActive = true), wifi.copy(isVpnActive = true))

        assertEquals(HomeConnectionKind.VPN, summary.kind)
        assertTrue(summary.canScanNetwork)
    }

    @Test
    fun `mobile data is a message without a scan`() {
        val summary = homeNetworkSummary(online, wifi.copy(isWifi = false, cidr = "10.64.0.0/24", gatewayIp = null))

        assertEquals(HomeConnectionKind.MOBILE_DATA, summary.kind)
        assertTrue(summary.isMessageOnly)
        assertFalse(summary.canScanNetwork)
        assertFalse(summary.canPingRouter)
    }

    @Test
    fun `no network at all is offline`() {
        val summary = homeNetworkSummary(NetworkStatus(), null)

        assertEquals(HomeConnectionKind.OFFLINE, summary.kind)
        assertTrue(summary.isMessageOnly)
        assertFalse(summary.canScanNetwork)
        assertFalse(summary.canPingRouter)
    }

    @Test
    fun `without a readable link the transport still names the connection`() {
        assertEquals(
            HomeConnectionKind.WIFI,
            homeNetworkSummary(online.copy(transport = Transport.WIFI), null).kind,
        )
        assertEquals(
            HomeConnectionKind.ETHERNET,
            homeNetworkSummary(online.copy(transport = Transport.ETHERNET), null).kind,
        )
        assertEquals(
            HomeConnectionKind.MOBILE_DATA,
            homeNetworkSummary(online.copy(transport = Transport.CELLULAR), null).kind,
        )
        assertEquals(
            HomeConnectionKind.VPN,
            homeNetworkSummary(online.copy(transport = Transport.VPN), null).kind,
        )
        assertEquals(
            HomeConnectionKind.OTHER,
            homeNetworkSummary(online.copy(transport = Transport.OTHER), null).kind,
        )
        assertEquals(HomeConnectionKind.OTHER, homeNetworkSummary(online, null).kind)
    }

    @Test
    fun `without a link there is nothing to scan or ping`() {
        val summary = homeNetworkSummary(online.copy(transport = Transport.WIFI), null)

        assertFalse(summary.canScanNetwork)
        assertFalse(summary.canPingRouter)
    }

    @Test
    fun `unknown gateway hides ping router only`() {
        val summary = homeNetworkSummary(online, wifi.copy(gatewayIp = null))

        assertTrue(summary.canScanNetwork)
        assertFalse(summary.canPingRouter)
    }
}
