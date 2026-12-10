package com.digiinn360.netlab.core.network.upnp

/** A parsed SSDP datagram: a search response, a NOTIFY announcement, or another host's M-SEARCH. */
data class SsdpMessage(
    val kind: Kind,
    /** Header names are upper-cased; the first occurrence of a repeated header wins. */
    val headers: Map<String, String>,
) {
    enum class Kind { RESPONSE, NOTIFY, SEARCH }

    val location: String? get() = headers["LOCATION"]
    val usn: String? get() = headers["USN"]
    val server: String? get() = headers["SERVER"]

    /** ST for responses, NT for NOTIFY. */
    val target: String? get() = headers["ST"] ?: headers["NT"]

    /** True for NOTIFY ssdp:byebye, which means the device is leaving. */
    val isByeBye: Boolean get() = kind == Kind.NOTIFY && headers["NTS"].equals(BYEBYE, ignoreCase = true)

    /** The device UUID from USN ("uuid:<id>::urn:..."), lower-cased, or null when USN has none. */
    val uuid: String? get() = usn?.let(SsdpMessageParser::uuidOf)

    private companion object {
        const val BYEBYE = "ssdp:byebye"
    }
}

/** Builds M-SEARCH requests and parses SSDP datagrams. Pure and bounded. */
object SsdpMessageParser {
    // The SSDP multicast group and port are fixed by the UPnP Device Architecture.
    @Suppress("kotlin:S1313")
    const val MULTICAST_ADDRESS = "239.255.255.250"
    const val PORT = 1900

    const val TARGET_ALL = "ssdp:all"
    const val TARGET_ROOT_DEVICE = "upnp:rootdevice"

    /** Seconds a device may wait before answering; responses spread across this window. */
    const val DEFAULT_MX = 2

    private const val MAX_HEADERS = 48
    private const val MAX_HEADER_VALUE_CHARS = 1_024
    private const val MAX_MX = 5
    private const val HTTP_OK = 200
    private const val UUID_PREFIX = "uuid:"
    private const val MAX_UUID_CHARS = 128

    fun buildMSearch(
        searchTarget: String,
        mx: Int = DEFAULT_MX,
    ): ByteArray {
        val boundedMx = mx.coerceIn(1, MAX_MX)
        val request =
            "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: $MULTICAST_ADDRESS:$PORT\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: $boundedMx\r\n" +
                "ST: $searchTarget\r\n" +
                "USER-AGENT: Android UPnP/1.1 NetLab360/1.0\r\n" +
                "\r\n"
        return request.toByteArray(Charsets.US_ASCII)
    }

    /** Parses one datagram; returns null for anything that is not a well-formed SSDP message. */
    fun parse(
        payload: ByteArray,
        length: Int = payload.size,
    ): SsdpMessage? {
        val usable = length.coerceIn(0, minOf(payload.size, UpnpLimits.MAX_DATAGRAM_BYTES))
        val lines = String(payload, 0, usable, Charsets.ISO_8859_1).split("\r\n", "\n")
        val kind = kindOf(lines.first().trim()) ?: return null
        return SsdpMessage(kind, parseHeaders(lines.drop(1)))
    }

    /** Extracts the lower-cased UUID from a USN or UDN value; null when there is none. */
    fun uuidOf(usnOrUdn: String): String? {
        val head = usnOrUdn.trim().substringBefore("::")
        if (!head.startsWith(UUID_PREFIX, ignoreCase = true)) return null
        val id = head.substring(UUID_PREFIX.length).trim().lowercase()
        return id.takeIf { it.isNotEmpty() && it.length <= MAX_UUID_CHARS && it.none(Char::isWhitespace) }
    }

    private fun kindOf(startLine: String): SsdpMessage.Kind? {
        val upper = startLine.uppercase()
        return when {
            upper.startsWith("HTTP/1.") -> {
                val status = startLine.split(' ').getOrNull(1)?.toIntOrNull()
                SsdpMessage.Kind.RESPONSE.takeIf { status == HTTP_OK }
            }

            upper.startsWith("NOTIFY ") -> {
                SsdpMessage.Kind.NOTIFY
            }

            upper.startsWith("M-SEARCH ") -> {
                SsdpMessage.Kind.SEARCH
            }

            else -> {
                null
            }
        }
    }

    private fun parseHeaders(lines: List<String>): Map<String, String> {
        val headers = linkedMapOf<String, String>()
        lines
            .asSequence()
            .takeWhile { it.isNotBlank() }
            .filter { it.indexOf(':') > 0 }
            .forEach { line ->
                val name = line.substringBefore(':').trim().uppercase()
                val value = line.substringAfter(':').trim().take(MAX_HEADER_VALUE_CHARS)
                if (headers.size < MAX_HEADERS && name.isNotEmpty() && name !in headers) headers[name] = value
            }
        return headers
    }
}
