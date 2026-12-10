package com.digiinn360.netlab.core.network.upnp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class UpnpUrlPolicyTest {
    @ParameterizedTest
    @ValueSource(
        strings = ["10.0.0.1", "172.16.5.4", "172.31.255.255", "192.168.1.1", "169.254.10.10", "fe80::1", "fd00::5"],
    )
    fun `private and link-local literals are LAN`(ip: String) {
        assertTrue(UpnpUrlPolicy.isLanAddress(ip))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "8.8.8.8", "172.32.0.1", "127.0.0.1", "0.0.0.0", "100.64.0.1",
            "2001:db8::1", "::1", "router.local", "", "fe80::1%wlan0",
        ],
    )
    fun `public, loopback, hostnames and scoped literals are not LAN`(ip: String) {
        assertFalse(UpnpUrlPolicy.isLanAddress(ip))
    }

    @Test
    fun `parses an http LOCATION on a LAN literal`() {
        val location = UpnpUrlPolicy.parseLocation("http://192.168.1.1:5000/rootDesc.xml?x=1")!!

        assertEquals("192.168.1.1", location.host)
        assertEquals(5000, location.port)
        assertEquals("/rootDesc.xml?x=1", location.requestTarget)
    }

    @Test
    fun `default port is 80 and an empty path becomes slash`() {
        val location = UpnpUrlPolicy.parseLocation("http://10.0.0.2")!!

        assertEquals(80, location.port)
        assertEquals("/", location.requestTarget)
    }

    @Test
    fun `IPv6 link-local LOCATION is accepted without brackets in host`() {
        assertEquals("fe80::2", UpnpUrlPolicy.parseLocation("http://[fe80::2]:49152/desc.xml")!!.host)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "http://203.0.113.7/desc.xml",
            "https://192.168.1.1/desc.xml",
            "http://router.lan/desc.xml",
            "http://user:pw@192.168.1.1/desc.xml",
            "file:///etc/passwd",
            "/relative/desc.xml",
            "http://192.168.1.1:0/desc.xml",
            "not a url",
        ],
    )
    fun `unsafe or malformed LOCATIONs are refused`(raw: String) {
        assertNull(UpnpUrlPolicy.parseLocation(raw))
    }

    @Test
    fun `isNonLocalLocation flags only well-formed public http URLs`() {
        assertTrue(UpnpUrlPolicy.isNonLocalLocation("http://203.0.113.7/desc.xml"))
        assertFalse(UpnpUrlPolicy.isNonLocalLocation("http://192.168.1.1/desc.xml"))
        assertFalse(UpnpUrlPolicy.isNonLocalLocation("garbage"))
        assertFalse(UpnpUrlPolicy.isNonLocalLocation(null))
    }

    @Test
    fun `presentationURL resolves relative to LOCATION`() {
        val base = UpnpUrlPolicy.parseLocation("http://192.168.1.1:5000/rootDesc.xml")!!

        assertEquals("http://192.168.1.1:5000/", UpnpUrlPolicy.resolvePresentationUrl("/", base))
        assertEquals("http://192.168.1.1:5000/admin", UpnpUrlPolicy.resolvePresentationUrl("admin", base))
    }

    @Test
    fun `presentationURL prefers a LAN URLBase and accepts https`() {
        val base = UpnpUrlPolicy.parseLocation("http://192.168.1.42:9197/dmr")!!

        assertEquals(
            "http://192.168.1.42:8080/ui",
            UpnpUrlPolicy.resolvePresentationUrl("ui", base, urlBase = "http://192.168.1.42:8080/"),
        )
        assertEquals("https://192.168.1.42/", UpnpUrlPolicy.resolvePresentationUrl("https://192.168.1.42/", base))
    }

    @Test
    fun `presentationURL on a public host or odd scheme is dropped`() {
        val base = UpnpUrlPolicy.parseLocation("http://192.168.1.42:9197/dmr")!!

        assertNull(UpnpUrlPolicy.resolvePresentationUrl("http://8.8.8.8/admin", base))
        assertNull(UpnpUrlPolicy.resolvePresentationUrl("javascript:alert(1)", base))
        assertNull(UpnpUrlPolicy.resolvePresentationUrl("  ", base))
        assertNull(UpnpUrlPolicy.resolvePresentationUrl(null, base))
    }

    @Test
    fun `an IPv6 LOCATION with a zone id is accepted and the zone is stripped from the host`() {
        val encoded = UpnpUrlPolicy.parseLocation("http://[fe80::2%25wlan0]:49152/desc.xml")
        val bare = UpnpUrlPolicy.parseLocation("http://[fe80::2%wlan0]:49152/desc.xml")

        assertEquals("fe80::2", encoded?.host)
        assertEquals(49152, encoded?.port)
        assertEquals("fe80::2", bare?.host)
    }

    @Test
    fun `isSameHost compares normalised literals and never resolves names`() {
        assertTrue(UpnpUrlPolicy.isSameHost("192.168.1.5", " 192.168.1.5 "))
        assertTrue(UpnpUrlPolicy.isSameHost("FE80::0:2", "[fe80::2%wlan0]"))
        assertTrue(UpnpUrlPolicy.isSameHost("::ffff:192.168.1.5", "192.168.1.5"))
        assertFalse(UpnpUrlPolicy.isSameHost("192.168.1.5", "192.168.1.6"))
        assertFalse(UpnpUrlPolicy.isSameHost("", ""))
        assertEquals("fe80::2", UpnpUrlPolicy.normalizeHost("[FE80::2%25wlan0]"))
    }
}
