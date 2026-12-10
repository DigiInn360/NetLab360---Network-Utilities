package com.digiinn360.netlab.core.network.watcher

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("WatcherHosts")
class WatcherHostsTest {
    @Test
    fun `private, loopback and link-local literals are private`() {
        listOf(
            "10.0.0.1",
            "172.16.4.2",
            "172.31.255.255",
            "192.168.1.1",
            "127.0.0.1",
            "169.254.10.20",
            "::1",
            "fe80::1",
            "fe80::1%wlan0",
            "[fe80::1]",
            "fd12:3456::1",
            "::ffff:192.168.0.10",
        ).forEach { assertTrue(WatcherHosts.isPrivateHost(it), it) }
    }

    @Test
    fun `local names are private`() {
        listOf("localhost", "LOCALHOST", "nas.local", "printer.local.", "dev.localhost")
            .forEach { assertTrue(WatcherHosts.isPrivateHost(it), it) }
    }

    @Test
    fun `public hosts and literals are not private`() {
        listOf(
            "1.1.1.1",
            "8.8.8.8",
            "172.32.0.1",
            "192.169.0.1",
            "2606:4700:4700::1111",
            "example.com",
            "local.example.com",
            "",
            "   ",
        ).forEach { assertFalse(WatcherHosts.isPrivateHost(it), it) }
    }
}
