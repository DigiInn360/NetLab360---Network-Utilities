package com.digiinn360.netlab.app.ui.screens.upnp

import com.digiinn360.netlab.app.ui.components.ToolAnnouncementPhase
import com.digiinn360.netlab.core.network.net.LocalNetworkBindingUnavailableException
import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpService
import com.digiinn360.netlab.core.network.upnp.UpnpSocketIoException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class UpnpScanStateTest {
    private val tv =
        UpnpDevice(id = "uuid:tv", ipAddress = "192.168.1.42", port = 9197, category = UpnpCategory.MEDIA_RENDERER)

    @Test
    fun `failures map to plain-language reasons`() {
        assertEquals(UpnpScanFailure.NETWORK_FAILED, UpnpSocketIoException("x", IOException()).toUpnpScanFailure())
        val unbound = LocalNetworkBindingUnavailableException("192.168.1.4")
        assertEquals(UpnpScanFailure.NETWORK_FAILED, unbound.toUpnpScanFailure())
        assertEquals(UpnpScanFailure.GENERAL, IllegalStateException().toUpnpScanFailure())
    }

    @Test
    fun `withDevice merges by id and recomputes the summary`() {
        val state = startingUpnpScan(6_000L).withDevice(tv).withDevice(tv.copy(friendlyName = "TV"))

        assertEquals(1, state.devices.size)
        assertEquals(
            "TV",
            state.summary.groups
                .single()
                .devices
                .single()
                .friendlyName,
        )
    }

    @Test
    fun `stop only applies while scanning`() {
        assertTrue(startingUpnpScan(6_000L).stoppedByUser().stoppedEarly)
        assertFalse(UpnpUiState().stoppedByUser().stoppedEarly)
    }

    @Test
    fun `network change clears results and notes it only when something was listed`() {
        assertTrue(UpnpUiState(devices = listOf(tv)).afterNetworkChange().clearedForNetworkChange)
        assertFalse(UpnpUiState().afterNetworkChange().clearedForNetworkChange)
    }

    @Test
    fun `progress is clamped`() {
        assertEquals(0.5f, upnpScanProgress(3_000L, 6_000L))
        assertEquals(1f, upnpScanProgress(9_000L, 6_000L))
        assertEquals(0f, upnpScanProgress(1_000L, 0L))
    }

    @Test
    fun `announcement phases follow the scan`() {
        assertNull(upnpAnnouncementPhase(UpnpUiState()))
        assertEquals(ToolAnnouncementPhase.RUNNING, upnpAnnouncementPhase(startingUpnpScan(6_000L)))
        assertEquals(ToolAnnouncementPhase.FINISHED, upnpAnnouncementPhase(startingUpnpScan(6_000L).completed(false)))
        assertEquals(ToolAnnouncementPhase.PARTIAL, upnpAnnouncementPhase(startingUpnpScan(6_000L).completed(true)))
        assertEquals(ToolAnnouncementPhase.ERROR, upnpAnnouncementPhase(UpnpUiState().failed(IOException())))
    }

    @Test
    fun `the search query survives a new scan and a network change`() {
        val filtered = UpnpUiState().withSearchQuery("tv")

        assertEquals("tv", startingUpnpScan(6_000L, filtered.searchQuery).searchQuery)
        assertEquals("tv", filtered.copy(devices = listOf(tv)).afterNetworkChange().searchQuery)
        assertEquals(UPNP_MAX_SEARCH_CHARS, UpnpUiState().withSearchQuery("x".repeat(200)).searchQuery.length)
    }

    @Test
    fun `the visible summary applies the search filter`() {
        val nas = UpnpDevice(id = "uuid:nas", ipAddress = "192.168.1.5", friendlyName = "Attic NAS")
        val state =
            startingUpnpScan(6_000L)
                .withDevice(tv)
                .withDevice(nas)
                .completed(false)
                .withSearchQuery("attic")

        assertEquals(listOf(nas), state.visibleSummary.groups.flatMap { it.devices })
        assertEquals(2, state.summary.totalDevices)
    }

    @Test
    fun `finishing or stopping records when the scan ended`() {
        assertEquals(42L, startingUpnpScan(6_000L).completed(false, finishedAtMillis = 42L).scannedAtMillis)
        assertEquals(7L, startingUpnpScan(6_000L).stoppedByUser(finishedAtMillis = 7L).scannedAtMillis)
    }

    @Test
    fun `devices keep arrival order while scanning and are sorted once done`() {
        val zulu = UpnpDevice(id = "z", ipAddress = "192.168.1.30", friendlyName = "Zulu")
        val alpha = UpnpDevice(id = "a", ipAddress = "192.168.1.4", friendlyName = "Alpha")
        val live = startingUpnpScan(6_000L).withDevice(zulu).withDevice(alpha)

        assertEquals(
            listOf("z", "a"),
            live.summary.groups
                .single()
                .devices
                .map { it.id },
        )
        assertEquals(
            listOf("a", "z"),
            live
                .completed(false)
                .summary.groups
                .single()
                .devices
                .map { it.id },
        )
    }

    @Test
    fun `panel follows phase and result count`() {
        assertEquals(UpnpPanel.IDLE, panelFor(UpnpUiState()))
        assertEquals(UpnpPanel.SCANNING, panelFor(startingUpnpScan(6_000L)))
        assertEquals(UpnpPanel.EMPTY, panelFor(startingUpnpScan(6_000L).completed(false)))
        assertEquals(UpnpPanel.RESULTS, panelFor(startingUpnpScan(6_000L).withDevice(tv).completed(false)))
    }
}

class UpnpFormattingTest {
    private val device = UpnpDevice(id = "uuid:a", ipAddress = "192.168.1.1", port = 5000)

    @Test
    fun `address includes the port and brackets IPv6`() {
        assertEquals("192.168.1.1:5000", UpnpFormatting.address(device))
        assertEquals("[fe80::1]:49152", UpnpFormatting.address(device.copy(ipAddress = "fe80::1", port = 49152)))
        assertEquals("192.168.1.1", UpnpFormatting.address(device.copy(port = null)))
    }

    @Test
    fun `service labels show the type and version`() {
        assertEquals("AVTransport v1", UpnpFormatting.serviceLabel("urn:schemas-upnp-org:service:AVTransport:1"))
        assertEquals("custom", UpnpFormatting.serviceLabel("custom"))
    }

    @Test
    fun `device type label and model line`() {
        assertEquals(
            "Media renderer",
            UpnpFormatting.deviceTypeLabel(device.copy(deviceType = "urn:schemas-upnp-org:device:MediaRenderer:1")),
        )
        assertNull(UpnpFormatting.deviceTypeLabel(device))
        assertEquals("XR-500 v2", UpnpFormatting.modelLine(device.copy(modelName = "XR-500", modelNumber = "v2")))
        assertEquals("XR-500", UpnpFormatting.modelLine(device.copy(modelName = "XR-500", modelNumber = "XR-500")))
        assertNull(UpnpFormatting.modelLine(device))
    }

    @Test
    fun `type names read as words with acronyms kept`() {
        assertEquals("Internet gateway device", UpnpFormatting.humanizeTypeName("InternetGatewayDevice"))
        assertEquals("WFA device", UpnpFormatting.humanizeTypeName("WFADevice"))
        assertEquals("Dial", UpnpFormatting.humanizeTypeName("dial"))
        assertEquals("--", UpnpFormatting.humanizeTypeName("--"))
    }

    @Test
    fun `scan time is shown as 24-hour clock time`() {
        assertEquals("13:05", UpnpFormatting.clockTime(47_100_000L, java.time.ZoneOffset.UTC))
    }

    @Test
    fun `radar contacts are stable and in range`() {
        val (bearing, range) = UpnpFormatting.radarContact("uuid:a")

        assertEquals(UpnpFormatting.radarContact("uuid:a"), bearing to range)
        assertTrue(bearing in 0f..360f)
        assertTrue(range in 0.3f..0.9f)
    }

    @Test
    fun `UpnpService is a plain value`() {
        assertEquals(UpnpService("t"), UpnpService("t"))
    }
}
