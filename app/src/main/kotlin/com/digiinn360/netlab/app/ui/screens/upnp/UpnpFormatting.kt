package com.digiinn360.netlab.app.ui.screens.upnp

import com.digiinn360.netlab.core.network.upnp.UpnpClassifier
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** Pure display helpers for the UPnP screen; kept out of composables so they are unit-tested. */
internal object UpnpFormatting {
    private const val FULL_TURN_DEGREES = 360
    private const val MIN_RANGE = 0.3f
    private const val RANGE_SPAN_STEPS = 60
    private const val RANGE_STEP = 0.01f
    private const val URN_VERSION_INDEX = 4
    private val TYPE_WORD = Regex("[A-Z]+(?![a-z])|[A-Z]?[a-z]+|[0-9]+")
    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /** "192.168.1.1:5000", "[fe80::1]:49152", or the bare address when the port is unknown. */
    fun address(device: UpnpDevice): String {
        val host = if (device.ipAddress.contains(':')) "[${device.ipAddress}]" else device.ipAddress
        return device.port?.let { "$host:$it" } ?: device.ipAddress
    }

    /** "AVTransport v1" from "urn:schemas-upnp-org:service:AVTransport:1"; other strings unchanged. */
    fun serviceLabel(serviceType: String): String {
        val name = UpnpClassifier.typeName(serviceType)
        val version = serviceType.split(':').getOrNull(URN_VERSION_INDEX)?.takeIf { it.isNotBlank() }
        return if (version != null && name != serviceType.trim()) "$name v$version" else name
    }

    /**
     * The deviceType chip text as words ("MediaRenderer" → "Media renderer", "WFADevice" →
     * "WFA device"), or null when the type is unknown.
     */
    fun deviceTypeLabel(device: UpnpDevice): String? =
        device.deviceType
            ?.let(UpnpClassifier::typeName)
            ?.takeIf { it.isNotBlank() }
            ?.let(::humanizeTypeName)

    /** Splits a CamelCase type name into a sentence-case phrase; acronyms keep their capitals. */
    fun humanizeTypeName(name: String): String {
        val words = TYPE_WORD.findAll(name).map { it.value }.toList()
        if (words.isEmpty()) return name
        return words
            .mapIndexed { index, word ->
                when {
                    word.length > 1 && word.all { it.isUpperCase() || it.isDigit() } -> word
                    index == 0 -> word.replaceFirstChar { it.uppercaseChar() }
                    else -> word.lowercase()
                }
            }.joinToString(" ")
    }

    /** "14:05" in the device's time zone, for "Scanned at". */
    fun clockTime(
        epochMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = CLOCK.format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    /** Model name and number joined ("XR-500 v2"), or null when neither is known. */
    fun modelLine(device: UpnpDevice): String? =
        listOfNotNull(device.modelName, device.modelNumber)
            .distinct()
            .joinToString(" ")
            .takeIf { it.isNotBlank() }

    /**
     * A stable radar contact for a device: the bearing and range come from its id, so a device
     * keeps its spot on the scope between recompositions and rescans.
     */
    fun radarContact(id: String): Pair<Float, Float> {
        val hash = abs(id.hashCode().toLong())
        val bearing = (hash % FULL_TURN_DEGREES).toFloat()
        val range = MIN_RANGE + ((hash / FULL_TURN_DEGREES) % RANGE_SPAN_STEPS) * RANGE_STEP
        return bearing to range
    }
}
