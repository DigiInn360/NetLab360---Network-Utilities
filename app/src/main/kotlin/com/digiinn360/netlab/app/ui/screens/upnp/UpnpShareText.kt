package com.digiinn360.netlab.app.ui.screens.upnp

import android.content.res.Resources
import androidx.annotation.StringRes
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.core.domain.UpnpResults
import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpDevice

/** The words used to name a device that did not name itself, resolved from resources. */
internal data class UpnpNameLabels(
    /** Singular, lower-case kind of device ("speaker", "media server"). */
    val kind: (UpnpCategory) -> String,
    /** "Sonos speaker" from a maker and a kind. */
    val makerKind: (String, String) -> String,
    /** "Unnamed speaker at 192.168.1.20" from a kind and an address. */
    val unnamed: (String, String) -> String,
)

internal fun upnpNameLabels(resources: Resources): UpnpNameLabels =
    UpnpNameLabels(
        kind = { category -> resources.getString(category.kindRes()) },
        makerKind = { maker, kind -> resources.getString(R.string.upnp_name_maker_kind, maker, kind) },
        unnamed = { kind, address -> resources.getString(R.string.upnp_name_unnamed, kind, address) },
    )

/** Every user-visible word in the UPnP Copy and Share text, resolved from resources. */
internal data class UpnpShareLabels(
    val names: UpnpNameLabels,
    val devicesCount: (Int) -> String,
    val filter: (String) -> String,
    val scannedAt: (String) -> String,
    val inProgress: String,
    val stopped: String,
    val complete: String,
    /** The group title of a category ("TVs and media players"). */
    val category: (UpnpCategory) -> String,
    val makerModel: (String, String) -> String,
    val services: (String) -> String,
    val portMapping: String,
)

internal fun upnpShareLabels(resources: Resources): UpnpShareLabels =
    UpnpShareLabels(
        names = upnpNameLabels(resources),
        devicesCount = { count -> resources.getQuantityString(R.plurals.upnp_share_count, count, count) },
        filter = { query -> resources.getString(R.string.upnp_share_filter, query) },
        scannedAt = { time -> resources.getString(R.string.upnp_scanned_at, time) },
        inProgress = resources.getString(R.string.upnp_share_in_progress),
        stopped = resources.getString(R.string.upnp_share_stopped),
        complete = resources.getString(R.string.upnp_share_complete),
        category = { category -> resources.getString(category.labelRes()) },
        makerModel = { maker, model -> resources.getString(R.string.upnp_maker_model, maker, model) },
        services = { joined -> resources.getString(R.string.upnp_share_services, joined) },
        portMapping = resources.getString(R.string.upnp_share_port_mapping),
    )

@StringRes
internal fun UpnpCategory.kindRes(): Int =
    when (this) {
        UpnpCategory.ROUTER -> R.string.upnp_kind_router
        UpnpCategory.ACCESS_POINT -> R.string.upnp_kind_access_point
        UpnpCategory.MEDIA_RENDERER -> R.string.upnp_kind_media_renderer
        UpnpCategory.STREAMING -> R.string.upnp_kind_streaming
        UpnpCategory.SPEAKER -> R.string.upnp_kind_speaker
        UpnpCategory.MEDIA_SERVER -> R.string.upnp_kind_media_server
        UpnpCategory.PRINTER -> R.string.upnp_kind_printer
        UpnpCategory.CAMERA -> R.string.upnp_kind_camera
        UpnpCategory.SMART_HOME -> R.string.upnp_kind_smart_home
        UpnpCategory.OTHER -> R.string.upnp_kind_other
    }

/** friendlyName, else model name, else "Maker kind", else "Unnamed kind at address". */
internal fun upnpDeviceName(
    device: UpnpDevice,
    labels: UpnpNameLabels,
): String {
    UpnpResults.nameOf(device)?.let { return it }
    val kind = labels.kind(device.category)
    return device.manufacturer?.let { labels.makerKind(it, kind) } ?: labels.unnamed(kind, device.ipAddress)
}

/** "Maker · Model number", or whichever part is known, or null. */
internal fun upnpMakerModel(
    device: UpnpDevice,
    join: (String, String) -> String,
): String? {
    val maker = device.manufacturer
    val model = UpnpFormatting.modelLine(device)
    return if (maker != null && model != null) join(maker, model) else maker ?: model
}

/**
 * Devices whose name, maker, model, address or services contain [query] (case-insensitive), in
 * their original order. A blank query keeps every device.
 */
internal fun filterUpnpDevices(
    devices: List<UpnpDevice>,
    query: String,
): List<UpnpDevice> {
    val needle = query.trim()
    if (needle.isEmpty()) return devices
    return devices.filter { device -> searchableText(device).any { it.contains(needle, ignoreCase = true) } }
}

private fun searchableText(device: UpnpDevice): Sequence<String> =
    sequenceOf(
        device.friendlyName,
        device.modelName,
        device.modelNumber,
        device.manufacturer,
        device.ipAddress,
        UpnpFormatting.address(device),
        UpnpFormatting.deviceTypeLabel(device),
    ).filterNotNull() +
        device.services.asSequence().flatMap { service ->
            sequenceOf(service.serviceType, UpnpFormatting.serviceLabel(service.serviceType))
        }

/**
 * The plain-text report behind Copy and Share: a short header (count, filter, scan state and
 * time), then one block per device in the order the list shows them.
 */
@Suppress("LongParameterList") // Mirrors the screen state the header describes.
internal fun buildUpnpShareText(
    devices: List<UpnpDevice>,
    labels: UpnpShareLabels,
    isScanning: Boolean = false,
    stoppedEarly: Boolean = false,
    scannedAt: String? = null,
    filterQuery: String = "",
): String =
    buildString {
        appendLine(labels.devicesCount(devices.size))
        if (filterQuery.isNotBlank()) appendLine(labels.filter(filterQuery.trim()))
        appendLine(
            when {
                isScanning -> labels.inProgress
                stoppedEarly -> labels.stopped
                else -> labels.complete
            },
        )
        if (!isScanning) scannedAt?.let { appendLine(labels.scannedAt(it)) }
        devices.forEach { device ->
            appendLine()
            append(buildUpnpDeviceDetails(device, labels))
        }
    }.trimEnd()

/** One device as plain text: name, maker and model, address and kind, services, port mapping. */
internal fun buildUpnpDeviceDetails(
    device: UpnpDevice,
    labels: UpnpShareLabels,
): String =
    buildString {
        appendLine(upnpDeviceName(device, labels.names))
        upnpMakerModel(device, labels.makerModel)?.let { appendLine("$INDENT$it") }
        appendLine("$INDENT${UpnpFormatting.address(device)} · ${labels.category(device.category)}")
        if (device.services.isNotEmpty()) {
            val joined = device.services.joinToString { UpnpFormatting.serviceLabel(it.serviceType) }
            appendLine("$INDENT${labels.services(joined)}")
        }
        if (device.portMappingAvailable) appendLine("$INDENT${labels.portMapping}")
    }

private const val INDENT = "  "
