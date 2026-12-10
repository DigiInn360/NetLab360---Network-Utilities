package com.digiinn360.netlab.core.network.ping

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PingHttpTargetTest {
    @Test
    fun `plain host becomes an https url`() {
        assertEquals(PingHttpTarget("example.com", "https://example.com/"), PingHttpTarget.parse(" Example.COM "))
    }

    @Test
    fun `ipv6 literal is bracketed in the default url`() {
        assertEquals("https://[2001:db8::1]/", PingHttpTarget.parse("2001:db8::1")?.url)
    }

    @Test
    fun `http and https urls keep their path and port`() {
        val target = PingHttpTarget.parse("http://example.com:8080/health")
        assertEquals("example.com", target?.host)
        assertEquals("http://example.com:8080/health", target?.url)
        assertEquals(PingHttpTarget("example.com", "https://example.com"), PingHttpTarget.parse("HTTPS://example.com"))
    }

    @Test
    fun `bracketed ipv6 url host is unwrapped`() {
        assertEquals("::1", PingHttpTarget.parse("http://[::1]:8080/")?.host)
    }

    @Test
    fun `unsupported or unusable input is rejected`() {
        assertNull(PingHttpTarget.parse(""))
        assertNull(PingHttpTarget.parse("ftp://example.com/"))
        assertNull(PingHttpTarget.parse("https://user:secret@example.com/"))
        assertNull(PingHttpTarget.parse("https:///path"))
        assertNull(PingHttpTarget.parse("not a host"))
    }
}
