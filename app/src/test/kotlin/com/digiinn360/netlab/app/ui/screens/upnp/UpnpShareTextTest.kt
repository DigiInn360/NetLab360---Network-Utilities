package com.digiinn360.netlab.app.ui.screens.upnp

import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpDescriptionStatus
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UpnpShareTextTest {
    private val names =
        UpnpNameLabels(
            kind = { it.name.lowercase().replace('_', ' ') },
            makerKind = { maker, kind -> "$maker $kind" },
            unnamed = { kind, address -> "Unnamed $kind at $address" },
        )

    private val labels =
        UpnpShareLabels(
            names = names,
            devicesCount = { "UPnP scan: $it devices" },
            filter = { "Filter: $it" },
            scannedAt = { "Scanned at $it" },
            inProgress = "Scan still running.",
            stopped = "Scan stopped early.",
            complete = "Scan complete.",
            category = { "group:${it.name}" },
            makerModel = { maker, model -> "$maker · $model" },
            services = { "Services: $it" },
            portMapping = "Port mapping: on",
        )

    private val router =
        UpnpDevice(
            id = "uuid:router",
            ipAddress = "192.168.1.1",
            port = 5000,
            friendlyName = "Home Gateway",
            manufacturer = "ExampleCorp",
            modelName = "XR-500",
            modelNumber = "v2",
            category = UpnpCategory.ROUTER,
            services = listOf(UpnpService("urn:schemas-upnp-org:service:WANIPConnection:1")),
            descriptionStatus = UpnpDescriptionStatus.LOADED,
            portMappingAvailable = true,
        )

    private val tv =
        UpnpDevice(
            id = "uuid:tv",
            ipAddress = "192.168.1.42",
            port = 9197,
            friendlyName = "Living Room TV",
            category = UpnpCategory.MEDIA_RENDERER,
            services = listOf(UpnpService("urn:schemas-upnp-org:service:AVTransport:1")),
        )

    @Test
    fun `device details list name, maker and model, address, category, services and port mapping`() {
        val details = buildUpnpDeviceDetails(router, labels)

        assertEquals(
            listOf(
                "Home Gateway",
                "  ExampleCorp · XR-500 v2",
                "  192.168.1.1:5000 · group:ROUTER",
                "  Services: WANIPConnection v1",
                "  Port mapping: on",
            ),
            details.trimEnd().lines(),
        )
    }

    @Test
    fun `the report has a header and one block per device in the given order`() {
        val report = buildUpnpShareText(listOf(router, tv), labels, scannedAt = "14:05")

        val lines = report.lines()
        assertEquals("UPnP scan: 2 devices", lines[0])
        assertEquals("Scan complete.", lines[1])
        assertEquals("Scanned at 14:05", lines[2])
        assertTrue(report.indexOf("Home Gateway") < report.indexOf("Living Room TV"), report)
    }

    @Test
    fun `share follows the search filter and says so`() {
        val shown = filterUpnpDevices(listOf(router, tv), "living")

        val report = buildUpnpShareText(shown, labels, filterQuery = " living ")

        assertTrue(report.contains("Filter: living"), report)
        assertTrue(report.contains("Living Room TV"), report)
        assertFalse(report.contains("Home Gateway"), report)
    }

    @Test
    fun `a running or stopped scan is marked as possibly incomplete and has no scan time yet`() {
        val running = buildUpnpShareText(emptyList(), labels, isScanning = true, scannedAt = "x")

        assertTrue(running.contains("still running"), running)
        assertFalse(running.contains("Scanned at"), running)
        assertTrue(buildUpnpShareText(emptyList(), labels, stoppedEarly = true).contains("stopped early"))
    }

    @Test
    fun `search matches name, maker, model, address and service names`() {
        val devices = listOf(router, tv)

        assertEquals(listOf(router), filterUpnpDevices(devices, "examplecorp"))
        assertEquals(listOf(router), filterUpnpDevices(devices, "XR-500"))
        assertEquals(listOf(tv), filterUpnpDevices(devices, "192.168.1.42"))
        assertEquals(listOf(tv), filterUpnpDevices(devices, "avtransport"))
        assertEquals(listOf(router), filterUpnpDevices(devices, "WANIPConnection v1"))
        assertEquals(devices, filterUpnpDevices(devices, "  "))
        assertTrue(filterUpnpDevices(devices, "printer").isEmpty())
    }

    @Test
    fun `names fall back from friendlyName to model, then maker and kind, then unnamed kind at address`() {
        val bare = UpnpDevice(id = "x", ipAddress = "192.168.1.20", category = UpnpCategory.SPEAKER)

        assertEquals("Home Gateway", upnpDeviceName(router, names))
        assertEquals("XR-500", upnpDeviceName(router.copy(friendlyName = null), names))
        assertEquals("Sonos speaker", upnpDeviceName(bare.copy(manufacturer = "Sonos"), names))
        assertEquals("Unnamed speaker at 192.168.1.20", upnpDeviceName(bare, names))
    }

    @Test
    fun `maker and model join only when both are known`() {
        val join: (String, String) -> String = { maker, model -> "$maker / $model" }

        assertEquals("ExampleCorp / XR-500 v2", upnpMakerModel(router, join))
        assertEquals("XR-500 v2", upnpMakerModel(router.copy(manufacturer = null), join))
        assertEquals(null, upnpMakerModel(tv, join))
    }
}
