package com.digiinn360.netlab.app.platform

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OwnNetworkTest {
    @Test
    fun `device cidr joins this device's address with the network prefix`() {
        assertEquals("192.168.1.23/24", OwnNetwork.deviceCidr("192.168.1.23", "192.168.1.0/24"))
        assertEquals("10.4.7.200/16", OwnNetwork.deviceCidr(" 10.4.7.200 ", "10.4.0.0/16"))
        assertEquals("172.16.0.5/32", OwnNetwork.deviceCidr("172.16.0.5", "172.16.0.5/32"))
    }

    @Test
    fun `device cidr is null when either part is missing or not IPv4`() {
        assertNull(OwnNetwork.deviceCidr(null, "192.168.1.0/24"))
        assertNull(OwnNetwork.deviceCidr("192.168.1.23", null))
        assertNull(OwnNetwork.deviceCidr("fe80::1", "192.168.1.0/24"))
        assertNull(OwnNetwork.deviceCidr("192.168.1.256", "192.168.1.0/24"))
        assertNull(OwnNetwork.deviceCidr("192.168.1", "192.168.1.0/24"))
        assertNull(OwnNetwork.deviceCidr("192.168.1.23", "192.168.1.0"))
        assertNull(OwnNetwork.deviceCidr("192.168.1.23", "192.168.1.0/33"))
        assertNull(OwnNetwork.deviceCidr("192.168.1.23", "192.168.1.0/"))
        assertNull(OwnNetwork.deviceCidr("192.168.1.23", "192.168.1.0/2/4"))
        assertNull(OwnNetwork.deviceCidr("192.168.1.23", "192.168.1.0/+8"))
    }

    @Test
    fun `directed broadcast sets every host bit of the network`() {
        assertEquals("192.168.1.255", OwnNetwork.directedBroadcast("192.168.1.0/24"))
        assertEquals("10.4.255.255", OwnNetwork.directedBroadcast("10.4.0.0/16"))
        assertEquals("192.168.1.127", OwnNetwork.directedBroadcast("192.168.1.64/26"))
        assertEquals("172.16.0.3", OwnNetwork.directedBroadcast("172.16.0.0/30"))
        assertEquals("255.255.255.255", OwnNetwork.directedBroadcast("0.0.0.0/0"))
    }

    @Test
    fun `directed broadcast works from a host address inside the network`() {
        assertEquals("192.168.1.255", OwnNetwork.directedBroadcast("192.168.1.23/24"))
    }

    @Test
    fun `point-to-point and single-host networks have no broadcast`() {
        assertNull(OwnNetwork.directedBroadcast("10.0.0.0/31"))
        assertNull(OwnNetwork.directedBroadcast("10.0.0.1/32"))
    }

    @Test
    fun `directed broadcast is null for missing or malformed input`() {
        assertNull(OwnNetwork.directedBroadcast(null))
        assertNull(OwnNetwork.directedBroadcast(""))
        assertNull(OwnNetwork.directedBroadcast("192.168.1.0"))
        assertNull(OwnNetwork.directedBroadcast("192.168.1.0/abc"))
        assertNull(OwnNetwork.directedBroadcast("192.168.01x.0/24"))
        assertNull(OwnNetwork.directedBroadcast("192.168..0/24"))
        assertNull(OwnNetwork.directedBroadcast("1192.168.1.0/24"))
        assertNull(OwnNetwork.directedBroadcast("fd00::/64"))
    }
}
