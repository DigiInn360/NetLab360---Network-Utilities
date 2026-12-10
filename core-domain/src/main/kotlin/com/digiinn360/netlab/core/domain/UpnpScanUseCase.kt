package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpLimits
import com.digiinn360.netlab.core.network.upnp.UpnpRepository
import com.digiinn360.netlab.core.network.upnp.UpnpUpdate
import kotlinx.coroutines.flow.Flow

/** Runs one UPnP/DLNA (SSDP) discovery scan. */
class UpnpScanUseCase(
    private val repository: UpnpRepository,
) {
    /** Throws [IllegalArgumentException] when [scanWindowMs] is outside the supported window. */
    operator fun invoke(scanWindowMs: Long = UpnpLimits.DEFAULT_SCAN_WINDOW_MS): Flow<UpnpUpdate> = repository.scan(UpnpLimits.requireValidScanWindow(scanWindowMs))
}

/** Devices of one category, in display order. */
data class UpnpCategoryGroup(
    val category: UpnpCategory,
    val devices: List<UpnpDevice>,
)

/** What the results screen shows: grouped devices and the routers that allow port mapping. */
data class UpnpScanSummary(
    val groups: List<UpnpCategoryGroup> = emptyList(),
    val portMappingRouters: List<UpnpDevice> = emptyList(),
    val totalDevices: Int = 0,
)

/** Pure list logic for UPnP results: merging live updates and grouping for display. */
object UpnpResults {
    private const val IPV4_OCTETS = 4
    private const val OCTET_MAX = 255
    private const val OCTET_BITS = 8

    /** Replaces the device with the same id, or appends it when new. */
    fun merge(
        devices: List<UpnpDevice>,
        updated: UpnpDevice,
    ): List<UpnpDevice> {
        val index = devices.indexOfFirst { it.id == updated.id }
        return if (index < 0) devices + updated else devices.toMutableList().also { it[index] = updated }
    }

    /**
     * Groups by category in [UpnpCategory] order.
     *
     * While a scan is [live], each group keeps the order devices were first heard in, so rows do
     * not jump as names arrive. Afterwards a group lists devices that allow port mapping first,
     * then by name (unnamed last), then by numeric address (so .9 comes before .10).
     */
    fun summarize(
        devices: List<UpnpDevice>,
        live: Boolean = false,
    ): UpnpScanSummary {
        val ordered = if (live) devices else devices.sortedWith(displayOrder)
        val groups =
            ordered
                .groupBy { it.category }
                .toSortedMap()
                .map { (category, members) -> UpnpCategoryGroup(category, members) }
        return UpnpScanSummary(
            groups = groups,
            portMappingRouters = devices.filter { it.portMappingAvailable }.sortedWith(displayOrder),
            totalDevices = devices.size,
        )
    }

    /** friendlyName, else model name, else the address. */
    fun displayName(device: UpnpDevice): String = nameOf(device) ?: device.ipAddress

    /** The name the device gave itself (friendlyName, else model name), or null. */
    fun nameOf(device: UpnpDevice): String? = device.friendlyName ?: device.modelName

    /** Orders addresses numerically: IPv4 by value first, then anything else as text. */
    val addressOrder: Comparator<String> =
        Comparator { a, b ->
            val left = ipv4Value(a)
            val right = ipv4Value(b)
            when {
                left != null && right != null -> left.compareTo(right)
                left != null -> -1
                right != null -> 1
                else -> a.compareTo(b, ignoreCase = true)
            }
        }

    private val displayOrder: Comparator<UpnpDevice> =
        compareBy<UpnpDevice> { !it.portMappingAvailable }
            .thenBy { nameOf(it) == null }
            .thenBy { nameOf(it)?.lowercase() }
            .thenBy(addressOrder) { it.ipAddress }
            .thenBy { it.id }

    private fun ipv4Value(address: String): Long? {
        val parts = address.split('.')
        if (parts.size != IPV4_OCTETS) return null
        var value = 0L
        for (part in parts) {
            val octet = part.toIntOrNull()?.takeIf { part.length in 1..3 && it in 0..OCTET_MAX } ?: return null
            value = (value shl OCTET_BITS) or octet.toLong()
        }
        return value
    }
}
