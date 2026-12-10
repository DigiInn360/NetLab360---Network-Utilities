package com.digiinn360.netlab.core.network.upnp

/**
 * Merges SSDP messages into one [UpnpDevice] per root device and decides which descriptions to
 * fetch. Devices are keyed by the USN's UUID, so the many responses a device sends for `ssdp:all`
 * (one per embedded device and service) collapse into a single entry.
 *
 * Not thread-safe: the scanner guards it with a mutex.
 */
class UpnpDeviceAccumulator(
    private val maxDevices: Int = UpnpLimits.MAX_DEVICES,
) {
    /** The outcome of one message: the device after merging and, at most once, a URL to fetch. */
    data class Change(
        val device: UpnpDevice,
        val isNew: Boolean,
        val fetch: UpnpLocation? = null,
    )

    private val devices = linkedMapOf<String, UpnpDevice>()
    private val fetchRequested = mutableSetOf<String>()

    /** True once a new device was ignored because [maxDevices] were already listed. */
    var truncated: Boolean = false
        private set

    val snapshot: List<UpnpDevice> get() = devices.values.toList()

    val size: Int get() = devices.size

    /** Returns null when the message changes nothing (M-SEARCH, byebye, duplicates, limit reached). */
    fun onMessage(
        message: SsdpMessage,
        sourceIp: String,
    ): Change? {
        val ignored = message.kind == SsdpMessage.Kind.SEARCH || message.isByeBye
        val key = keyOf(message, sourceIp)
        val existing = devices[key]
        val overLimit = existing == null && devices.size >= maxDevices
        if (overLimit && !ignored) truncated = true
        return if (ignored || overLimit) null else record(key, existing, message, sourceIp)
    }

    private fun record(
        key: String,
        existing: UpnpDevice?,
        message: SsdpMessage,
        sourceIp: String,
    ): Change? {
        val merged = merge(existing ?: newDevice(key, sourceIp), message, sourceIp)
        val fetch = nextFetch(key, merged)
        val resolved = withUnfetchableStatus(merged, message, sourceIp)
        devices[key] = resolved
        val changed = resolved != existing || fetch != null
        return if (changed) Change(resolved, isNew = existing == null, fetch = fetch) else null
    }

    /** Applies a fetched description; returns the updated device, or null if it is unknown. */
    fun onDescription(
        id: String,
        location: UpnpLocation,
        description: UpnpDeviceDescription,
    ): UpnpDevice? {
        val current = devices[id] ?: return null
        val services = description.services.take(UpnpLimits.MAX_SERVICES_PER_DEVICE)
        val updated =
            current.copy(
                friendlyName = description.friendlyName ?: current.friendlyName,
                manufacturer = description.manufacturer,
                modelName = description.modelName,
                modelNumber = description.modelNumber,
                modelDescription = description.modelDescription,
                deviceType = description.deviceType ?: current.deviceType,
                category =
                    UpnpClassifier.categoryOf(
                        description.deviceType,
                        description.embeddedDeviceTypes,
                        current.searchTargets,
                    ),
                presentationUrl =
                    UpnpUrlPolicy.resolvePresentationUrl(description.presentationUrl, location, description.urlBase),
                services = services,
                descriptionStatus = UpnpDescriptionStatus.LOADED,
                portMappingAvailable = UpnpClassifier.hasPortMapping(services),
            )
        devices[id] = updated
        return updated
    }

    /** Marks a description fetch as failed; returns the updated device, or null if unknown. */
    fun onDescriptionFailed(id: String): UpnpDevice? {
        val current = devices[id] ?: return null
        val updated = current.copy(descriptionStatus = UpnpDescriptionStatus.FAILED)
        devices[id] = updated
        return updated
    }

    private fun keyOf(
        message: SsdpMessage,
        sourceIp: String,
    ): String =
        message.uuid?.let { "uuid:$it" }
            ?: message.location
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { "location:$it" }
            ?: "ip:$sourceIp"

    /** The address always comes from the datagram's sender, never from what LOCATION claims. */
    private fun newDevice(
        key: String,
        sourceIp: String,
    ): UpnpDevice = UpnpDevice(id = key, ipAddress = UpnpUrlPolicy.normalizeHost(sourceIp))

    private fun merge(
        device: UpnpDevice,
        message: SsdpMessage,
        sourceIp: String,
    ): UpnpDevice {
        val target = UpnpText.clean(message.target, MAX_TARGET_CHARS)
        val targets =
            target
                ?.takeIf { device.searchTargets.size < UpnpLimits.MAX_SEARCH_TARGETS_PER_DEVICE }
                ?.let { device.searchTargets + it }
                ?: device.searchTargets
        val location = if (device.locationUrl == null) acceptedLocation(message, sourceIp) else null
        val withLocation =
            if (location != null) {
                device.copy(
                    ipAddress = UpnpUrlPolicy.normalizeHost(sourceIp),
                    port = location.port,
                    locationUrl = location.url,
                    // A device that first sent an unusable LOCATION may later send a good one.
                    descriptionStatus =
                        if (device.descriptionStatus in UNFETCHABLE) {
                            UpnpDescriptionStatus.PENDING
                        } else {
                            device.descriptionStatus
                        },
                )
            } else {
                device
            }
        val category =
            if (withLocation.descriptionStatus == UpnpDescriptionStatus.LOADED) {
                withLocation.category
            } else {
                UpnpClassifier.categoryOf(withLocation.deviceType, emptyList(), targets)
            }
        return withLocation.copy(
            server = withLocation.server ?: UpnpText.clean(message.server, MAX_SERVER_CHARS),
            searchTargets = targets,
            category = category,
        )
    }

    /** A LOCATION on a LAN literal whose host is the sender itself; anything else is not fetched. */
    private fun acceptedLocation(
        message: SsdpMessage,
        sourceIp: String,
    ): UpnpLocation? = UpnpUrlPolicy.parseLocation(message.location)?.takeIf { UpnpUrlPolicy.isSameHost(it.host, sourceIp) }

    private fun nextFetch(
        key: String,
        device: UpnpDevice,
    ): UpnpLocation? {
        // locationUrl is only ever set from an accepted LOCATION, so it is safe to fetch.
        val location = UpnpUrlPolicy.parseLocation(device.locationUrl)
        val shouldFetch = location != null && device.descriptionStatus == UpnpDescriptionStatus.PENDING
        return if (shouldFetch && fetchRequested.add(key)) location else null
    }

    /** Explains why a device that has no usable LOCATION yet will not be described. */
    private fun withUnfetchableStatus(
        device: UpnpDevice,
        message: SsdpMessage,
        sourceIp: String,
    ): UpnpDevice {
        val claimed = UpnpUrlPolicy.parseLocation(message.location)
        val status =
            when {
                device.locationUrl != null || device.descriptionStatus != UpnpDescriptionStatus.PENDING -> {
                    null
                }

                UpnpUrlPolicy.isNonLocalLocation(message.location) -> {
                    UpnpDescriptionStatus.REFUSED_NON_LOCAL
                }

                claimed != null && !UpnpUrlPolicy.isSameHost(claimed.host, sourceIp) -> {
                    UpnpDescriptionStatus.LOCATION_MISMATCH
                }

                else -> {
                    null
                }
            }
        return status?.let { device.copy(descriptionStatus = it) } ?: device
    }

    private companion object {
        const val MAX_TARGET_CHARS = 256
        const val MAX_SERVER_CHARS = 256
        val UNFETCHABLE =
            setOf(UpnpDescriptionStatus.REFUSED_NON_LOCAL, UpnpDescriptionStatus.LOCATION_MISMATCH)
    }
}
