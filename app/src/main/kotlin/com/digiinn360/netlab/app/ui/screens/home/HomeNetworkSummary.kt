package com.digiinn360.netlab.app.ui.screens.home

import com.digiinn360.netlab.app.platform.LinkInfo
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.platform.Transport

/** How this device is connected, as the Home "Your network" card names it. */
enum class HomeConnectionKind { WIFI, ETHERNET, MOBILE_DATA, VPN, OTHER, OFFLINE }

/** What the Home card shows about the network this device is on. */
data class HomeNetworkSummary(
    val kind: HomeConnectionKind,
    val localIp: String? = null,
    val gatewayIp: String? = null,
    val cidr: String? = null,
    /** The link is Wi-Fi or Ethernet, so the devices on it can be scanned. */
    val onLocalLan: Boolean = false,
) {
    /** Offline and mobile data get a short message instead of addresses and actions. */
    val isMessageOnly: Boolean
        get() = kind == HomeConnectionKind.OFFLINE || kind == HomeConnectionKind.MOBILE_DATA

    /** "Scan this network" is offered only for a Wi-Fi or Ethernet network with a known range. */
    val canScanNetwork: Boolean
        get() = !isMessageOnly && onLocalLan && cidr != null

    /** "Ping router" needs a known default gateway. */
    val canPingRouter: Boolean
        get() = !isMessageOnly && gatewayIp != null
}

sealed interface HomeNetworkState {
    data object Loading : HomeNetworkState

    data class Ready(
        val summary: HomeNetworkSummary,
    ) : HomeNetworkState
}

/**
 * Combines the live connectivity [status] with the selected local [link] (null when Android
 * reports no IPv4 Wi-Fi, Ethernet or cellular link) into what the Home card shows.
 */
internal fun homeNetworkSummary(
    status: NetworkStatus,
    link: LinkInfo?,
): HomeNetworkSummary {
    if (link == null) {
        val kind =
            if (!status.hasInternet && !status.hasLocalNetwork) {
                HomeConnectionKind.OFFLINE
            } else {
                when (status.transport) {
                    Transport.WIFI -> HomeConnectionKind.WIFI
                    Transport.ETHERNET -> HomeConnectionKind.ETHERNET
                    Transport.CELLULAR -> HomeConnectionKind.MOBILE_DATA
                    Transport.VPN -> HomeConnectionKind.VPN
                    Transport.OTHER, null -> HomeConnectionKind.OTHER
                }
            }
        return HomeNetworkSummary(kind = kind)
    }
    val onLocalLan = link.isWifi || link.isEthernet
    val kind =
        when {
            link.isVpnActive || status.vpnActive -> HomeConnectionKind.VPN

            link.isWifi -> HomeConnectionKind.WIFI

            link.isEthernet -> HomeConnectionKind.ETHERNET

            // The selected local link is only ever Wi-Fi, Ethernet or cellular.
            else -> HomeConnectionKind.MOBILE_DATA
        }
    return HomeNetworkSummary(
        kind = kind,
        localIp = link.localIp,
        gatewayIp = link.gatewayIp,
        cidr = link.cidr,
        onLocalLan = onLocalLan,
    )
}
