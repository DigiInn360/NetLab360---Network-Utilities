package com.digiinn360.netlab.core.network.upnp

/** The parts of a UPnP device description (the LOCATION XML) that the scanner shows. */
data class UpnpDeviceDescription(
    val friendlyName: String? = null,
    val manufacturer: String? = null,
    val modelName: String? = null,
    val modelNumber: String? = null,
    val modelDescription: String? = null,
    val deviceType: String? = null,
    val udn: String? = null,
    /** Raw presentationURL; may be relative. */
    val presentationUrl: String? = null,
    val urlBase: String? = null,
    /** Services of the root device and every embedded device, de-duplicated by type. */
    val services: List<UpnpService> = emptyList(),
    val embeddedDeviceTypes: List<String> = emptyList(),
)

/** Reads a device description with [TinyXmlParser]; DTDs and entities are refused. */
object UpnpDescriptionParser {
    private const val MAX_FIELD_CHARS = 256

    fun parse(xml: String): UpnpDeviceDescription? {
        val root = TinyXmlParser.parse(xml)?.takeIf { it.name.equals("root", ignoreCase = true) }
        val device = root?.child("device") ?: return null
        val services = linkedMapOf<String, UpnpService>()
        val embeddedTypes = mutableListOf<String>()
        collectServices(device, services)
        collectEmbedded(device, services, embeddedTypes, depth = 0)
        return UpnpDeviceDescription(
            friendlyName = device.field("friendlyName"),
            manufacturer = device.field("manufacturer"),
            modelName = device.field("modelName"),
            modelNumber = device.field("modelNumber"),
            modelDescription = device.field("modelDescription"),
            deviceType = device.field("deviceType"),
            udn = device.field("UDN"),
            presentationUrl = device.field("presentationURL"),
            urlBase = root.field("URLBase"),
            services = services.values.toList(),
            embeddedDeviceTypes = embeddedTypes,
        )
    }

    private fun collectEmbedded(
        device: XmlNode,
        services: MutableMap<String, UpnpService>,
        embeddedTypes: MutableList<String>,
        depth: Int,
    ) {
        if (depth >= MAX_NESTING) return
        val children = device.child("deviceList")?.childrenNamed("device").orEmpty()
        for (child in children) {
            if (embeddedTypes.size >= UpnpLimits.MAX_EMBEDDED_DEVICES) return
            child.field("deviceType")?.let { embeddedTypes += it }
            collectServices(child, services)
            collectEmbedded(child, services, embeddedTypes, depth + 1)
        }
    }

    private fun collectServices(
        device: XmlNode,
        into: MutableMap<String, UpnpService>,
    ) {
        val entries = device.child("serviceList")?.childrenNamed("service").orEmpty()
        for (entry in entries) {
            val type = entry.field("serviceType")
            if (type != null && (type in into || into.size < UpnpLimits.MAX_SERVICES_PER_DEVICE)) {
                into.getOrPut(type) { UpnpService(serviceType = type, serviceId = entry.field("serviceId")) }
            }
        }
    }

    private fun XmlNode.field(name: String): String? = UpnpText.clean(childText(name), MAX_FIELD_CHARS)

    private const val MAX_NESTING = 6
}

/**
 * Cleans text a device chose (friendlyName, manufacturer, SERVER and the like) before it is shown,
 * copied or shared: whitespace runs collapse to one space, and control characters, zero-width
 * marks and bidirectional overrides are dropped, so a name cannot hide or reorder what follows it.
 */
object UpnpText {
    private val WHITESPACE_RUN = Regex("\\s+")

    /** The cleaned text, at most [maxChars] long, or null when nothing visible is left. */
    fun clean(
        raw: String?,
        maxChars: Int,
    ): String? {
        if (raw == null) return null
        // Whitespace becomes spaces before hidden characters go, so "a<TAB>b" stays two words.
        val visible = raw.replace(WHITESPACE_RUN, " ").filterNot(::isHidden).replace(WHITESPACE_RUN, " ")
        return visible
            .trim()
            .take(maxChars)
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    private fun isHidden(c: Char): Boolean =
        Character.isISOControl(c) ||
            c in '\u200B'..'\u200F' ||
            c in '\u202A'..'\u202E' ||
            c in '\u2066'..'\u2069'
}

/** Maps deviceType / service URNs to display categories and security observations. */
object UpnpClassifier {
    private const val URN_TYPE_INDEX = 3

    private val routerTypes = setOf("internetgatewaydevice", "wandevice", "wanconnectiondevice")
    private val portMappingServices = setOf("wanipconnection", "wanpppconnection")

    /**
     * The category of a device. The root deviceType decides first; a generic root ("Basic" or
     * unknown) falls back to its embedded device types and SSDP targets, ranked by [PRIORITY].
     */
    fun categoryOf(
        deviceType: String?,
        embeddedTypes: List<String> = emptyList(),
        searchTargets: Collection<String> = emptyList(),
    ): UpnpCategory {
        val root = deviceType?.let(::categoryOfType)
        if (root != null && root != UpnpCategory.OTHER) return root
        return mostSpecific((embeddedTypes + searchTargets).map(::categoryOfType))
    }

    /**
     * The category that wins when several types disagree, by fixed priority rather than by the
     * order responses arrived in, so a device does not change group between scans.
     */
    fun mostSpecific(categories: Collection<UpnpCategory>): UpnpCategory = categories.minByOrNull(PRIORITY::indexOf) ?: UpnpCategory.OTHER

    /** Most to least specific: a router that also renders media is listed as a router. */
    val PRIORITY: List<UpnpCategory> =
        listOf(
            UpnpCategory.ROUTER,
            UpnpCategory.ACCESS_POINT,
            UpnpCategory.MEDIA_RENDERER,
            UpnpCategory.MEDIA_SERVER,
            UpnpCategory.PRINTER,
            UpnpCategory.CAMERA,
            UpnpCategory.SPEAKER,
            UpnpCategory.SMART_HOME,
            UpnpCategory.STREAMING,
            UpnpCategory.OTHER,
        )

    /** The bare type name of a URN ("urn:schemas-upnp-org:device:MediaRenderer:1" → "MediaRenderer"). */
    fun typeName(urn: String): String {
        val parts = urn.trim().split(':')
        return if (parts.size > URN_TYPE_INDEX && parts[0].equals("urn", ignoreCase = true)) {
            parts[URN_TYPE_INDEX]
        } else {
            urn.trim()
        }
    }

    /** True when the services include WANIPConnection or WANPPPConnection (UPnP IGD port mapping). */
    fun hasPortMapping(services: List<UpnpService>): Boolean = services.any { typeName(it.serviceType).lowercase() in portMappingServices }

    @Suppress("CyclomaticComplexMethod") // A flat lookup table reads better than nested maps.
    private fun categoryOfType(urn: String): UpnpCategory {
        val lower = urn.lowercase()
        val name = typeName(urn).lowercase()
        return when {
            name in routerTypes -> UpnpCategory.ROUTER

            name == "wfadevice" -> UpnpCategory.ACCESS_POINT

            name == "mediarenderer" -> UpnpCategory.MEDIA_RENDERER

            name == "mediaserver" -> UpnpCategory.MEDIA_SERVER

            name == "zoneplayer" -> UpnpCategory.SPEAKER

            lower.startsWith("urn:dial-multiscreen-org:") || lower.startsWith("roku:") ||
                lower.startsWith("urn:roku-com:") -> UpnpCategory.STREAMING

            name == "printer" || name == "scanner" -> UpnpCategory.PRINTER

            name == "digitalsecuritycamera" || name.contains("camera") -> UpnpCategory.CAMERA

            name in smartHomeTypes || lower.startsWith("urn:belkin:") -> UpnpCategory.SMART_HOME

            else -> UpnpCategory.OTHER
        }
    }

    private val smartHomeTypes =
        setOf("binarylight", "dimmablelight", "lighting", "hvac_system", "hvac_zonethermostat", "sensormanagement")
}
