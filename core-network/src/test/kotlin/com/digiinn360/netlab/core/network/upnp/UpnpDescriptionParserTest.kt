package com.digiinn360.netlab.core.network.upnp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UpnpDescriptionParserTest {
    @Test
    fun `router description yields identity fields and services from embedded devices`() {
        val description = UpnpDescriptionParser.parse(UpnpFixtures.ROUTER_DESCRIPTION)!!

        assertEquals("Home Router & Gateway", description.friendlyName)
        assertEquals("ExampleCorp", description.manufacturer)
        assertEquals("XR-500", description.modelName)
        assertEquals("v2", description.modelNumber)
        assertEquals("urn:schemas-upnp-org:device:InternetGatewayDevice:1", description.deviceType)
        assertEquals("uuid:${UpnpFixtures.ROUTER_UUID}", description.udn)
        assertEquals("/", description.presentationUrl)
        assertEquals(
            listOf(
                "urn:schemas-upnp-org:service:Layer3Forwarding:1",
                "urn:schemas-upnp-org:service:WANIPConnection:1",
            ),
            description.services.map { it.serviceType },
        )
        assertEquals("urn:upnp-org:serviceId:WANIPConn1", description.services[1].serviceId)
        assertEquals(
            listOf("urn:schemas-upnp-org:device:WANDevice:1", "urn:schemas-upnp-org:device:WANConnectionDevice:1"),
            description.embeddedDeviceTypes,
        )
    }

    @Test
    fun `renderer description reads CDATA names, URLBase and de-duplicates services`() {
        val description = UpnpDescriptionParser.parse(UpnpFixtures.RENDERER_DESCRIPTION)!!

        assertEquals("Living Room TV", description.friendlyName)
        assertEquals("http://192.168.1.42:9197/", description.urlBase)
        assertEquals(2, description.services.size)
    }

    @Test
    fun `XXE payload and non-description XML are rejected`() {
        assertNull(UpnpDescriptionParser.parse(UpnpFixtures.XXE_DESCRIPTION))
        assertNull(UpnpDescriptionParser.parse("<html><body>hi</body></html>"))
        assertNull(UpnpDescriptionParser.parse("<root><specVersion/></root>"))
    }

    @Test
    fun `whitespace runs in fields collapse to single spaces`() {
        val xml = "<root><device><friendlyName>  My\n   Printer </friendlyName></device></root>"

        assertEquals("My Printer", UpnpDescriptionParser.parse(xml)!!.friendlyName)
    }

    @Test
    fun `service list is capped`() {
        val services =
            (1..200).joinToString("") { "<service><serviceType>urn:x:service:S$it:1</serviceType></service>" }
        val xml = "<root><device><serviceList>$services</serviceList></device></root>"

        assertEquals(UpnpLimits.MAX_SERVICES_PER_DEVICE, UpnpDescriptionParser.parse(xml)!!.services.size)
    }

    @Test
    fun `bidi overrides, zero-width marks and control entities are removed from names`() {
        val xml =
            "<root><device><friendlyName>Printer&#x202E;gpj.exe</friendlyName>" +
                "<manufacturer>Ac&#x200B;me&#1;</manufacturer><modelName>\u2066M1\u2069</modelName></device></root>"

        val description = UpnpDescriptionParser.parse(xml)!!

        assertEquals("Printergpj.exe", description.friendlyName)
        assertEquals("Acme&#1;", description.manufacturer)
        assertEquals("M1", description.modelName)
    }

    @Test
    fun `a name made only of hidden characters counts as missing`() {
        val xml = "<root><device><friendlyName>&#x200B;&#x202E;</friendlyName></device></root>"

        assertNull(UpnpDescriptionParser.parse(xml)!!.friendlyName)
    }

    @Test
    fun `UpnpText drops ISO controls and the listed format characters`() {
        assertEquals("ab c", UpnpText.clean("a\u0000b \u200F\u202A\u2067 c\u009F", 64))
        assertEquals("abc", UpnpText.clean("abcdef", 3))
        assertNull(UpnpText.clean(null, 10))
    }
}

class UpnpClassifierTest {
    @Test
    fun `device types map to friendly categories`() {
        fun category(type: String) = UpnpClassifier.categoryOf(type)

        assertEquals(UpnpCategory.ROUTER, category("urn:schemas-upnp-org:device:InternetGatewayDevice:2"))
        assertEquals(UpnpCategory.MEDIA_RENDERER, category("urn:schemas-upnp-org:device:MediaRenderer:1"))
        assertEquals(UpnpCategory.MEDIA_SERVER, category("urn:schemas-upnp-org:device:MediaServer:4"))
        assertEquals(UpnpCategory.PRINTER, category("urn:schemas-upnp-org:device:Printer:1"))
        assertEquals(UpnpCategory.CAMERA, category("urn:schemas-upnp-org:device:DigitalSecurityCamera:1"))
        assertEquals(UpnpCategory.SPEAKER, category("urn:schemas-upnp-org:device:ZonePlayer:1"))
        assertEquals(UpnpCategory.STREAMING, category("urn:dial-multiscreen-org:device:dial:1"))
        assertEquals(UpnpCategory.ACCESS_POINT, category("urn:schemas-wifialliance-org:device:WFADevice:1"))
        assertEquals(UpnpCategory.SMART_HOME, category("urn:schemas-upnp-org:device:BinaryLight:1"))
        assertEquals(UpnpCategory.SMART_HOME, category("urn:Belkin:device:controllee:1"))
        assertEquals(UpnpCategory.OTHER, category("urn:schemas-upnp-org:device:Basic:1"))
    }

    @Test
    fun `generic root falls back to embedded types, then search targets`() {
        assertEquals(
            UpnpCategory.ROUTER,
            UpnpClassifier.categoryOf(
                "urn:schemas-upnp-org:device:Basic:1",
                embeddedTypes = listOf("urn:schemas-upnp-org:device:WANDevice:1"),
            ),
        )
        assertEquals(
            UpnpCategory.MEDIA_SERVER,
            UpnpClassifier.categoryOf(
                null,
                searchTargets = listOf("upnp:rootdevice", "urn:schemas-upnp-org:device:MediaServer:1"),
            ),
        )
        assertEquals(UpnpCategory.OTHER, UpnpClassifier.categoryOf(null))
    }

    @Test
    fun `typeName extracts the URN type and leaves other strings alone`() {
        assertEquals("MediaRenderer", UpnpClassifier.typeName("urn:schemas-upnp-org:device:MediaRenderer:1"))
        assertEquals("upnp:rootdevice", UpnpClassifier.typeName("upnp:rootdevice"))
    }

    @Test
    fun `port mapping is flagged only for WANIPConnection or WANPPPConnection`() {
        fun mapping(type: String) = UpnpClassifier.hasPortMapping(listOf(UpnpService("urn:schemas-upnp-org:service:$type")))

        assertTrue(mapping("WANIPConnection:2"))
        assertTrue(mapping("WANPPPConnection:1"))
        assertFalse(mapping("Layer3Forwarding:1"))
        assertFalse(UpnpClassifier.hasPortMapping(emptyList()))
    }

    @Test
    fun `when only targets are known the most specific category wins whatever the order`() {
        val server = "urn:schemas-upnp-org:device:MediaServer:1"
        val renderer = "urn:schemas-upnp-org:device:MediaRenderer:1"
        val dial = "urn:dial-multiscreen-org:device:dial:1"

        fun fromTargets(vararg targets: String) = UpnpClassifier.categoryOf(null, searchTargets = targets.toList())

        assertEquals(UpnpCategory.MEDIA_RENDERER, fromTargets(server, renderer))
        assertEquals(UpnpCategory.MEDIA_RENDERER, fromTargets(dial, renderer))
        assertEquals(UpnpCategory.MEDIA_SERVER, fromTargets(dial, server))
        assertEquals(UpnpCategory.OTHER, UpnpClassifier.mostSpecific(emptyList()))
    }
}
