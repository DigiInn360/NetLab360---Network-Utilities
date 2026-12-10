package com.digiinn360.netlab.app.ui.screens.watcher

import androidx.annotation.StringRes
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.navigation.HostTool
import com.digiinn360.netlab.app.ui.navigation.ToolDestination
import com.digiinn360.netlab.app.ui.navigation.ToolIntentCodec
import com.digiinn360.netlab.core.domain.WatchTargetDraft
import com.digiinn360.netlab.core.network.watcher.WatchMethod

/**
 * A one-tap starting target in the add form. [nameRes] is both the chip label and the saved name.
 * Applying a preset fills name, method and address and leaves interval and switches alone.
 */
data class WatcherPreset(
    @param:StringRes val nameRes: Int,
    val method: WatchMethod,
    val host: String,
    val url: String = "",
) {
    fun applyTo(
        draft: WatchTargetDraft,
        name: String,
    ): WatchTargetDraft = draft.copy(name = name, method = method, host = host, url = url)
}

/** The add-form presets. Pure, so the list is unit-tested. */
object WatcherPresets {
    val CLOUDFLARE_DNS = WatcherPreset(R.string.watcher_preset_cloudflare, WatchMethod.ICMP, "1.1.1.1")
    val GOOGLE_DNS = WatcherPreset(R.string.watcher_preset_google_dns, WatchMethod.ICMP, "8.8.8.8")
    val GOOGLE_WEB =
        WatcherPreset(R.string.watcher_preset_google_web, WatchMethod.HTTP, "www.google.com", "https://www.google.com")

    /** The presets to offer; "Your router" comes first when the [gateway] is known. */
    fun forGateway(gateway: String?): List<WatcherPreset> =
        buildList {
            gateway?.trim()?.takeIf { it.isNotEmpty() }?.let { add(router(it)) }
            add(CLOUDFLARE_DNS)
            add(GOOGLE_DNS)
            add(GOOGLE_WEB)
        }

    fun router(gateway: String): WatcherPreset = WatcherPreset(R.string.watcher_preset_router, WatchMethod.ICMP, gateway)
}

/**
 * The add-form draft for a "Watch this" handoff, or null when [rawIntent] is absent, malformed, or
 * not addressed to Watcher. Only the host is carried; the user picks the rest in the form.
 */
internal fun watcherHandoffDraft(rawIntent: String?): WatchTargetDraft? {
    val intent = rawIntent?.let(ToolIntentCodec::decode) ?: return null
    val target = intent.destination as? ToolDestination.HostTarget ?: return null
    if (target.tool != HostTool.WATCHER) return null
    return WatchTargetDraft(host = target.host.value)
}
