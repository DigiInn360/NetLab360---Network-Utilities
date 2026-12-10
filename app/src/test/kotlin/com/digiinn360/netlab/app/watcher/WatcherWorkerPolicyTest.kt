package com.digiinn360.netlab.app.watcher

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("WatcherWorker background policy")
class WatcherWorkerPolicyTest {
    @Test
    fun `local-only hosts are skipped off the local network`() {
        assertFalse(WatcherWorker.shouldCheckInBackground("192.168.1.1", onLocalNetwork = false))
        assertFalse(WatcherWorker.shouldCheckInBackground("nas.local", onLocalNetwork = false))
        assertTrue(WatcherWorker.shouldCheckInBackground("192.168.1.1", onLocalNetwork = true))
    }

    @Test
    fun `public hosts are always checked`() {
        assertTrue(WatcherWorker.shouldCheckInBackground("example.com", onLocalNetwork = false))
        assertTrue(WatcherWorker.shouldCheckInBackground("1.1.1.1", onLocalNetwork = false))
    }
}
