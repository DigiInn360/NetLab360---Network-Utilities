package com.digiinn360.netlab.core.network.upnp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UpnpDeviceAccumulatorTest {
    private fun message(raw: String) = requireNotNull(SsdpMessageParser.parse(raw.toByteArray()))

    private fun response(
        uuid: String,
        target: String,
        location: String = "http://192.168.1.50:8080/desc.xml",
    ) = message("HTTP/1.1 200 OK\r\nST: $target\r\nUSN: uuid:$uuid::$target\r\nLOCATION: $location\r\n\r\n")

    @Test
    fun `responses sharing a UUID merge into one device and fetch once`() {
        val accumulator = UpnpDeviceAccumulator()

        val first = accumulator.onMessage(message(UpnpFixtures.ROUTER_RESPONSE), "192.168.1.1")
        val second = accumulator.onMessage(message(UpnpFixtures.ROUTER_ROOT_RESPONSE), "192.168.1.1")

        assertNotNull(first)
        assertTrue(first!!.isNew)
        assertEquals("http://192.168.1.1:5000/rootDesc.xml", first.fetch?.url)
        assertEquals(UpnpCategory.ROUTER, first.device.category)
        assertEquals("192.168.1.1", first.device.ipAddress)
        assertEquals(5000, first.device.port)
        assertEquals("Linux/5.4 UPnP/1.1 MiniUPnPd/2.2.1", first.device.server)

        assertNotNull(second)
        assertFalse(second!!.isNew)
        assertNull(second.fetch)
        assertEquals(2, second.device.searchTargets.size)
        assertEquals(1, accumulator.size)
    }

    @Test
    fun `an identical repeat changes nothing`() {
        val accumulator = UpnpDeviceAccumulator()
        accumulator.onMessage(message(UpnpFixtures.ROUTER_RESPONSE), "192.168.1.1")

        assertNull(accumulator.onMessage(message(UpnpFixtures.ROUTER_RESPONSE), "192.168.1.1"))
    }

    @Test
    fun `M-SEARCH echoes and byebye notifications are ignored`() {
        val accumulator = UpnpDeviceAccumulator()
        val bye = "NOTIFY * HTTP/1.1\r\nNT: upnp:rootdevice\r\nNTS: ssdp:byebye\r\nUSN: uuid:x::upnp:rootdevice\r\n\r\n"

        assertNull(accumulator.onMessage(message(String(SsdpMessageParser.buildMSearch("ssdp:all"))), "192.168.1.9"))
        assertNull(accumulator.onMessage(message(bye), "192.168.1.9"))
        assertEquals(0, accumulator.size)
    }

    @Test
    fun `a non-local LOCATION is refused, not fetched, and the responder address is kept`() {
        val accumulator = UpnpDeviceAccumulator()

        val change = accumulator.onMessage(message(UpnpFixtures.PUBLIC_LOCATION_RESPONSE), "192.168.1.66")!!

        assertNull(change.fetch)
        assertEquals("192.168.1.66", change.device.ipAddress)
        assertNull(change.device.locationUrl)
        assertEquals(UpnpDescriptionStatus.REFUSED_NON_LOCAL, change.device.descriptionStatus)
    }

    @Test
    fun `devices without USN are keyed by LOCATION`() {
        val accumulator = UpnpDeviceAccumulator()
        val raw = "HTTP/1.1 200 OK\r\nST: upnp:rootdevice\r\nLOCATION: http://192.168.1.7/d.xml\r\n\r\n"

        accumulator.onMessage(message(raw), "192.168.1.7")
        accumulator.onMessage(message(raw.replace("upnp:rootdevice", "ssdp:all")), "192.168.1.7")

        assertEquals(1, accumulator.size)
        assertEquals("location:http://192.168.1.7/d.xml", accumulator.snapshot.single().id)
    }

    @Test
    fun `the device limit truncates new devices but still merges known ones`() {
        val accumulator = UpnpDeviceAccumulator(maxDevices = 1)
        accumulator.onMessage(response("a", "upnp:rootdevice"), "192.168.1.50")

        assertNull(accumulator.onMessage(response("b", "upnp:rootdevice"), "192.168.1.51"))
        assertTrue(accumulator.truncated)
        assertNotNull(accumulator.onMessage(response("a", "ssdp:all"), "192.168.1.50"))
        assertEquals(1, accumulator.size)
    }

    @Test
    fun `search targets per device are capped`() {
        val accumulator = UpnpDeviceAccumulator()
        repeat(40) { accumulator.onMessage(response("a", "urn:x:service:S$it:1"), "192.168.1.50") }

        assertEquals(
            UpnpLimits.MAX_SEARCH_TARGETS_PER_DEVICE,
            accumulator.snapshot
                .single()
                .searchTargets.size,
        )
    }

    @Test
    fun `a description fills identity, category, presentation URL and port-mapping flag`() {
        val accumulator = UpnpDeviceAccumulator()
        val change = accumulator.onMessage(message(UpnpFixtures.ROUTER_ROOT_RESPONSE), "192.168.1.1")!!
        val description = UpnpDescriptionParser.parse(UpnpFixtures.ROUTER_DESCRIPTION)!!

        val device = accumulator.onDescription(change.device.id, change.fetch!!, description)!!

        assertEquals("Home Router & Gateway", device.friendlyName)
        assertEquals("ExampleCorp", device.manufacturer)
        assertEquals("XR-500", device.modelName)
        assertEquals(UpnpCategory.ROUTER, device.category)
        assertEquals("http://192.168.1.1:5000/", device.presentationUrl)
        assertEquals(UpnpDescriptionStatus.LOADED, device.descriptionStatus)
        assertTrue(device.portMappingAvailable)
    }

    @Test
    fun `a renderer with a public presentation URL keeps no web page and no port-mapping flag`() {
        val accumulator = UpnpDeviceAccumulator()
        val change = accumulator.onMessage(message(UpnpFixtures.TV_NOTIFY), "192.168.1.42")!!

        val device =
            accumulator.onDescription(
                change.device.id,
                change.fetch!!,
                UpnpDescriptionParser.parse(UpnpFixtures.RENDERER_DESCRIPTION)!!,
            )!!

        assertEquals(UpnpCategory.MEDIA_RENDERER, device.category)
        assertNull(device.presentationUrl)
        assertFalse(device.portMappingAvailable)
    }

    @Test
    fun `failed descriptions are marked and unknown ids are ignored`() {
        val accumulator = UpnpDeviceAccumulator()
        val change = accumulator.onMessage(message(UpnpFixtures.TV_NOTIFY), "192.168.1.42")!!

        val failed = accumulator.onDescriptionFailed(change.device.id)!!
        assertEquals(UpnpDescriptionStatus.FAILED, failed.descriptionStatus)
        assertNull(accumulator.onDescriptionFailed("missing"))
    }

    @Test
    fun `a LOCATION on the sender's own address is fetched`() {
        val accumulator = UpnpDeviceAccumulator()

        val change = accumulator.onMessage(response("a", "upnp:rootdevice"), "192.168.1.50")!!

        assertEquals("http://192.168.1.50:8080/desc.xml", change.fetch?.url)
        assertEquals("192.168.1.50", change.device.ipAddress)
        assertEquals(UpnpDescriptionStatus.PENDING, change.device.descriptionStatus)
    }

    @Test
    fun `a LOCATION naming another LAN host is not fetched and the sender address is kept`() {
        val accumulator = UpnpDeviceAccumulator()

        val change =
            accumulator.onMessage(response("a", "upnp:rootdevice", "http://192.168.1.1/desc.xml"), "192.168.1.77")!!

        assertNull(change.fetch)
        assertNull(change.device.locationUrl)
        assertNull(change.device.port)
        assertEquals("192.168.1.77", change.device.ipAddress)
        assertEquals(UpnpDescriptionStatus.LOCATION_MISMATCH, change.device.descriptionStatus)
    }

    @Test
    fun `a mismatched device that later sends its own LOCATION is fetched`() {
        val accumulator = UpnpDeviceAccumulator()
        accumulator.onMessage(response("a", "upnp:rootdevice", "http://192.168.1.1/desc.xml"), "192.168.1.77")

        val change =
            accumulator.onMessage(response("a", "ssdp:all", "http://192.168.1.77:80/desc.xml"), "192.168.1.77")!!

        assertEquals("http://192.168.1.77:80/desc.xml", change.fetch?.url)
        assertEquals(UpnpDescriptionStatus.PENDING, change.device.descriptionStatus)
    }

    @Test
    fun `an IPv6 sender with a zone matches its own LOCATION`() {
        val accumulator = UpnpDeviceAccumulator()

        val change =
            accumulator.onMessage(response("v6", "upnp:rootdevice", "http://[fe80::2]:49152/d.xml"), "fe80::2%wlan0")!!

        assertEquals("fe80::2", change.device.ipAddress)
        assertEquals("fe80::2", change.fetch?.host)
    }

    @Test
    fun `before a description arrives the category follows a fixed priority, not arrival order`() {
        val accumulator = UpnpDeviceAccumulator()
        accumulator.onMessage(response("a", "urn:schemas-upnp-org:device:MediaServer:1"), "192.168.1.50")

        val gateway = response("a", "urn:schemas-upnp-org:device:InternetGatewayDevice:1")
        val change = accumulator.onMessage(gateway, "192.168.1.50")!!

        assertEquals(UpnpCategory.ROUTER, change.device.category)
    }

    @Test
    fun `the SERVER header is stripped of control characters`() {
        val accumulator = UpnpDeviceAccumulator()
        val raw =
            "HTTP/1.1 200 OK\r\nST: upnp:rootdevice\r\nUSN: uuid:s::upnp:rootdevice\r\n" +
                "SERVER: Linux\u0007 UPnP/1.0\u001B\r\nLOCATION: http://192.168.1.50/d.xml\r\n\r\n"

        val change = accumulator.onMessage(message(raw), "192.168.1.50")!!

        assertEquals("Linux UPnP/1.0", change.device.server)
    }
}
