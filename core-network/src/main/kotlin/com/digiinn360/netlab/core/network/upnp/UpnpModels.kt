package com.digiinn360.netlab.core.network.upnp

import java.io.IOException

/** What kind of device a UPnP root device is, derived from its deviceType URN. Ordered for display. */
enum class UpnpCategory {
    ROUTER,
    ACCESS_POINT,
    MEDIA_RENDERER,
    STREAMING,
    SPEAKER,
    MEDIA_SERVER,
    PRINTER,
    CAMERA,
    SMART_HOME,
    OTHER,
}

/** One service a device lists in its description, such as WANIPConnection or AVTransport. */
data class UpnpService(
    val serviceType: String,
    val serviceId: String? = null,
)

/** Whether the device description (the LOCATION XML) was read. */
enum class UpnpDescriptionStatus {
    /** Waiting for the HTTP fetch, or the device sent no LOCATION. */
    PENDING,
    LOADED,

    /** The fetch timed out, failed, was too large or was not parseable. */
    FAILED,

    /** LOCATION pointed outside the local network, so it was not fetched. */
    REFUSED_NON_LOCAL,

    /**
     * LOCATION named a different host than the one that sent the datagram. SSDP is unauthenticated,
     * so one LAN host could otherwise make the app fetch from another; such a LOCATION is not fetched.
     */
    LOCATION_MISMATCH,
}

/** One UPnP root device, merged from every SSDP response that shared its UUID. */
data class UpnpDevice(
    /** Stable key: the device UUID, or the LOCATION URL, or the responder address. */
    val id: String,
    /** The address the SSDP datagram came from (IPv6 zone stripped), never an address taken from LOCATION. */
    val ipAddress: String,
    val port: Int? = null,
    val locationUrl: String? = null,
    /** SSDP SERVER header, such as "Linux/5.4 UPnP/1.0 MiniUPnPd/2.2". */
    val server: String? = null,
    /** ST/NT values heard for this device (bounded). */
    val searchTargets: Set<String> = emptySet(),
    val friendlyName: String? = null,
    val manufacturer: String? = null,
    val modelName: String? = null,
    val modelNumber: String? = null,
    val modelDescription: String? = null,
    val deviceType: String? = null,
    val category: UpnpCategory = UpnpCategory.OTHER,
    /** Absolute http(s) URL of the device web page, only when it points at a local address. */
    val presentationUrl: String? = null,
    val services: List<UpnpService> = emptyList(),
    val descriptionStatus: UpnpDescriptionStatus = UpnpDescriptionStatus.PENDING,
    /** A router lists WANIPConnection/WANPPPConnection, so LAN apps can ask it to open ports. */
    val portMappingAvailable: Boolean = false,
)

sealed class UpnpUpdate {
    /** A device was heard for the first time ([isNew]) or gained details (description, more targets). */
    data class DeviceUpdated(
        val device: UpnpDevice,
        val isNew: Boolean,
    ) : UpnpUpdate()

    data class ScanComplete(
        val totalFound: Int,
        /** True when the device limit was reached and later responders were ignored. */
        val truncated: Boolean = false,
    ) : UpnpUpdate()
}

/** No Wi-Fi or Ethernet network can carry SSDP multicast (cellular, VPN-only or offline). */
class UpnpNoLocalNetworkException : IOException("No Wi-Fi or Ethernet network can carry UPnP discovery traffic")

/** Sending or receiving SSDP datagrams failed. */
class UpnpSocketIoException(
    message: String,
    cause: Throwable,
) : IOException(message, cause)

/** A description could not be fetched; [reason] is for diagnostics only. */
class UpnpFetchException(
    val reason: Reason,
    message: String,
) : IOException(message) {
    enum class Reason { HTTP_STATUS, TOO_LARGE, MALFORMED, NON_LOCAL }
}

/** Limits that bound one scan; every loop, list and read is capped. */
object UpnpLimits {
    const val DEFAULT_SCAN_WINDOW_MS = 6_000L
    const val MIN_SCAN_WINDOW_MS = 2_000L
    const val MAX_SCAN_WINDOW_MS = 15_000L

    const val MAX_DEVICES = 64
    const val MAX_SEARCH_TARGETS_PER_DEVICE = 16
    const val MAX_SERVICES_PER_DEVICE = 64
    const val MAX_EMBEDDED_DEVICES = 32
    const val MAX_DATAGRAM_BYTES = 8_192
    const val MAX_DESCRIPTION_BYTES = 65_536
    const val MAX_PARALLEL_FETCHES = 4

    const val CONNECT_TIMEOUT_MS = 2_000
    const val READ_TIMEOUT_MS = 3_000
    const val FETCH_DEADLINE_MS = 4_000L

    /** After the listening window, pending description fetches get this long to finish. */
    const val FETCH_GRACE_MS = 3_000L

    /** M-SEARCH rounds are sent at these offsets from the start of the window. */
    val SEARCH_ROUND_OFFSETS_MS: List<Long> = listOf(0L, 1_000L, 2_500L)

    fun requireValidScanWindow(scanWindowMs: Long): Long {
        require(scanWindowMs in MIN_SCAN_WINDOW_MS..MAX_SCAN_WINDOW_MS) {
            "UPnP scan window must be between $MIN_SCAN_WINDOW_MS and $MAX_SCAN_WINDOW_MS ms"
        }
        return scanWindowMs
    }
}
