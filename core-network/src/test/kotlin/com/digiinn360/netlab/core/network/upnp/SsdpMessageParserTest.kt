package com.digiinn360.netlab.core.network.upnp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SsdpMessageParserTest {
    @Test
    fun `M-SEARCH carries the multicast host, discover MAN, MX and target`() {
        val text = String(SsdpMessageParser.buildMSearch("ssdp:all", mx = 2), Charsets.US_ASCII)

        assertTrue(text.startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(text.contains("HOST: 239.255.255.250:1900\r\n"))
        assertTrue(text.contains("MAN: \"ssdp:discover\"\r\n"))
        assertTrue(text.contains("MX: 2\r\n"))
        assertTrue(text.contains("ST: ssdp:all\r\n"))
        assertTrue(text.endsWith("\r\n\r\n"))
    }

    @Test
    fun `MX is clamped to the 1 to 5 second range`() {
        assertTrue(String(SsdpMessageParser.buildMSearch("ssdp:all", mx = 99)).contains("MX: 5\r\n"))
        assertTrue(String(SsdpMessageParser.buildMSearch("ssdp:all", mx = 0)).contains("MX: 1\r\n"))
    }

    @Test
    fun `parses a search response with case-insensitive headers`() {
        val message = SsdpMessageParser.parse(UpnpFixtures.ROUTER_RESPONSE.toByteArray())

        assertNotNull(message)
        assertEquals(SsdpMessage.Kind.RESPONSE, message!!.kind)
        assertEquals("http://192.168.1.1:5000/rootDesc.xml", message.location)
        assertEquals("urn:schemas-upnp-org:device:InternetGatewayDevice:1", message.target)
        assertEquals("Linux/5.4 UPnP/1.1 MiniUPnPd/2.2.1", message.server)
        assertEquals(UpnpFixtures.ROUTER_UUID, message.uuid)
        assertEquals("", message.headers["EXT"])
    }

    @Test
    fun `parses NOTIFY with bare LF line endings and NT as target`() {
        val message = SsdpMessageParser.parse(UpnpFixtures.TV_NOTIFY.toByteArray())!!

        assertEquals(SsdpMessage.Kind.NOTIFY, message.kind)
        assertEquals("urn:schemas-upnp-org:device:MediaRenderer:1", message.target)
        assertEquals("aaaa-bbbb", message.uuid)
        assertFalse(message.isByeBye)
    }

    @Test
    fun `byebye NOTIFY is recognised`() {
        val bye = "NOTIFY * HTTP/1.1\r\nNT: upnp:rootdevice\r\nNTS: ssdp:byebye\r\nUSN: uuid:x::upnp:rootdevice\r\n\r\n"

        assertTrue(SsdpMessageParser.parse(bye.toByteArray())!!.isByeBye)
    }

    @Test
    fun `non-200 responses and garbage are rejected`() {
        assertNull(SsdpMessageParser.parse("HTTP/1.1 404 Not Found\r\n\r\n".toByteArray()))
        assertNull(SsdpMessageParser.parse("hello world".toByteArray()))
        assertNull(SsdpMessageParser.parse(ByteArray(0)))
    }

    @Test
    fun `M-SEARCH from another host parses as SEARCH`() {
        val search = SsdpMessageParser.parse(SsdpMessageParser.buildMSearch("ssdp:all"))

        assertEquals(SsdpMessage.Kind.SEARCH, search!!.kind)
    }

    @Test
    fun `first occurrence of a repeated header wins and header count is bounded`() {
        val repeated = "HTTP/1.1 200 OK\r\nLOCATION: http://192.168.1.2/a\r\nLocation: http://192.168.1.3/b\r\n\r\n"
        assertEquals("http://192.168.1.2/a", SsdpMessageParser.parse(repeated.toByteArray())!!.location)

        val many =
            buildString {
                append("HTTP/1.1 200 OK\r\n")
                repeat(200) { append("X-H$it: v\r\n") }
                append("\r\n")
            }
        assertEquals(48, SsdpMessageParser.parse(many.toByteArray())!!.headers.size)
    }

    @Test
    fun `uuidOf extracts and lower-cases the UUID, rejecting non-uuid USNs`() {
        assertEquals("abc-def", SsdpMessageParser.uuidOf("uuid:ABC-DEF::upnp:rootdevice"))
        assertEquals("abc", SsdpMessageParser.uuidOf("UUID:abc"))
        assertNull(SsdpMessageParser.uuidOf("urn:schemas-upnp-org:device:Basic:1"))
        assertNull(SsdpMessageParser.uuidOf("uuid:"))
        assertNull(SsdpMessageParser.uuidOf("uuid:has space"))
    }
}
