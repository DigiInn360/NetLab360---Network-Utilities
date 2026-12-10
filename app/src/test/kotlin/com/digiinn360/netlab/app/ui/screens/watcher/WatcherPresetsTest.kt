package com.digiinn360.netlab.app.ui.screens.watcher

import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.navigation.HostTool
import com.digiinn360.netlab.app.ui.navigation.ToolDestination
import com.digiinn360.netlab.app.ui.navigation.ToolHost
import com.digiinn360.netlab.app.ui.navigation.ToolIntent
import com.digiinn360.netlab.app.ui.navigation.ToolIntentCodec
import com.digiinn360.netlab.core.domain.WatchDraftValidator
import com.digiinn360.netlab.core.domain.WatchTargetDraft
import com.digiinn360.netlab.core.network.watcher.WatchInterval
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("WatcherPresets")
class WatcherPresetsTest {
    @Test
    fun `without a gateway the public presets are offered`() {
        val presets = WatcherPresets.forGateway(null)
        assertEquals(
            listOf(WatcherPresets.CLOUDFLARE_DNS, WatcherPresets.GOOGLE_DNS, WatcherPresets.GOOGLE_WEB),
            presets,
        )
        assertEquals(presets, WatcherPresets.forGateway("  "))
    }

    @Test
    fun `a known gateway adds your router first`() {
        val presets = WatcherPresets.forGateway("192.168.1.1")
        assertEquals(4, presets.size)
        val router = presets.first()
        assertEquals(R.string.watcher_preset_router, router.nameRes)
        assertEquals(WatchMethod.ICMP, router.method)
        assertEquals("192.168.1.1", router.host)
    }

    @Test
    fun `preset addresses are what the request asked for`() {
        assertEquals(WatchMethod.ICMP to "1.1.1.1", WatcherPresets.CLOUDFLARE_DNS.let { it.method to it.host })
        assertEquals(WatchMethod.ICMP to "8.8.8.8", WatcherPresets.GOOGLE_DNS.let { it.method to it.host })
        assertEquals(WatchMethod.HTTP, WatcherPresets.GOOGLE_WEB.method)
        assertEquals("https://www.google.com", WatcherPresets.GOOGLE_WEB.url)
    }

    @Test
    fun `every preset makes a valid target and keeps the chosen interval`() {
        val base = WatchTargetDraft(interval = WatchInterval.SIXTY_MINUTES, enabled = false)
        WatcherPresets.forGateway("10.0.0.1").forEach { preset ->
            val draft = preset.applyTo(base, "Name")
            assertEquals("Name", draft.name)
            assertEquals(WatchInterval.SIXTY_MINUTES, draft.interval)
            assertEquals(false, draft.enabled)
            assertNotNull(WatchDraftValidator.toTarget(draft, "id"), preset.toString())
        }
    }

    @Test
    fun `handoff draft carries only a watcher host`() {
        val watch =
            ToolIntentCodec.encode(ToolIntent(ToolDestination.HostTarget(HostTool.WATCHER, ToolHost("nas.local"))))
        assertEquals(WatchTargetDraft(host = "nas.local"), watcherHandoffDraft(watch))
        val ping = ToolIntentCodec.encode(ToolIntent(ToolDestination.HostTarget(HostTool.PING, ToolHost("nas.local"))))
        assertNull(watcherHandoffDraft(ping))
        assertNull(watcherHandoffDraft("ti1.@@"))
        assertNull(watcherHandoffDraft(null))
    }
}
