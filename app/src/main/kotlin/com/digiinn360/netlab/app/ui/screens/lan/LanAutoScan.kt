package com.digiinn360.netlab.app.ui.screens.lan

/**
 * Everything that decides whether the LAN scanner may start scanning on its own when it opens.
 * Each flag is true when that condition allows the automatic scan, except [vpnActive],
 * [formRestored] and [userEditedSubnet], which block it.
 */
internal data class LanAutoScanConditions(
    /** The "Scan my network when LAN Scanner opens" setting. */
    val settingEnabled: Boolean,
    /** A subnet or result came back from saved state or the last visit. */
    val formRestored: Boolean,
    /** The user changed the subnet field before the decision was made. */
    val userEditedSubnet: Boolean,
    /** The subnet in the field was detected from the active network, not the built-in fallback. */
    val subnetFromNetwork: Boolean,
    /** The detected link is Wi-Fi or Ethernet (not mobile data or unknown). */
    val onLocalLan: Boolean,
    val vpnActive: Boolean,
    /** The OS reports local-network access as allowed after the screen's permission request. */
    val permissionAllowed: Boolean,
    /** No scan, result or error is on screen. */
    val idle: Boolean,
    /** The subnet can be scanned within the time limit at the current settings. */
    val fitsScanLimit: Boolean,
)

/** True only when every condition allows the LAN scanner to start scanning by itself. */
internal fun shouldAutoStartLanScan(conditions: LanAutoScanConditions): Boolean =
    with(conditions) {
        settingEnabled &&
            !formRestored &&
            !userEditedSubnet &&
            subnetFromNetwork &&
            onLocalLan &&
            !vpnActive &&
            permissionAllowed &&
            idle &&
            fitsScanLimit
    }
