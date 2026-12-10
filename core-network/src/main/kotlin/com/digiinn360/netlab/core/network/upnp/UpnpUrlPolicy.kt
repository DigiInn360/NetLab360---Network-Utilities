package com.digiinn360.netlab.core.network.upnp

import com.digiinn360.netlab.core.network.HostValidator
import java.net.InetAddress
import java.net.URI

/** A description URL that is safe to fetch: plain HTTP to a private or link-local IP literal. */
data class UpnpLocation(
    val url: String,
    val host: String,
    val port: Int,
    /** Path plus query, never empty. */
    val requestTarget: String,
)

/**
 * Decides which URLs from SSDP and description XML may be fetched or shown.
 *
 * SSDP responses are unauthenticated: any host on the LAN can claim any LOCATION. Only IP
 * literals in private or link-local ranges are accepted, so a response can never make the app
 * request a public host or resolve a hostname (no SSRF-style surprises).
 */
object UpnpUrlPolicy {
    private const val MAX_URL_CHARS = 512
    private const val HTTP_DEFAULT_PORT = 80
    private const val HTTPS_DEFAULT_PORT = 443
    private const val MAX_PORT = 65_535
    private const val IPV4_BYTES = 4
    private const val OCTET_MASK = 0xff

    /** Parses a LOCATION header; null unless it is http://<LAN IP literal>[:port]/path. */
    fun parseLocation(raw: String?): UpnpLocation? {
        val uri = parseUri(raw)?.takeIf { it.scheme.equals("http", ignoreCase = true) }
        val host = uri?.let(::lanHostOf)
        val port = uri?.let { portOf(it, HTTP_DEFAULT_PORT) }
        if (uri == null || host == null || port == null) return null
        val path = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val target = uri.rawQuery?.let { "$path?$it" } ?: path
        return UpnpLocation(url = uri.toString(), host = host, port = port, requestTarget = target)
    }

    /** True when LOCATION is a well-formed http URL whose host is not a local IP literal. */
    fun isNonLocalLocation(raw: String?): Boolean {
        val uri = parseUri(raw)
        return uri != null && uri.scheme.equals("http", ignoreCase = true) && uri.host != null && lanHostOf(uri) == null
    }

    /**
     * Resolves a presentationURL against URLBase (when present) or the LOCATION URL.
     * Returns an absolute http(s) URL on a local IP literal, or null.
     */
    fun resolvePresentationUrl(
        presentationUrl: String?,
        base: UpnpLocation,
        urlBase: String? = null,
    ): String? {
        val raw = presentationUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_URL_CHARS }
        val baseUri = parseUri(urlBase)?.takeIf { lanHostOf(it) != null } ?: parseUri(base.url)
        val resolved = if (raw != null && baseUri != null) runCatching { baseUri.resolve(raw) }.getOrNull() else null
        return resolved?.takeIf(::isLocalWebUrl)?.toString()
    }

    /** True for private (RFC 1918), link-local and IPv6 unique-local/link-local literals. */
    fun isLanAddress(ip: String): Boolean {
        val literal = ip.trim().removePrefix("[").removeSuffix("]")
        val isLiteral =
            !literal.contains('%') && (HostValidator.isValidIpv4(literal) || HostValidator.isValidIpv6(literal))
        // Validated as a literal first, so this parses rather than resolving a hostname.
        val bytes = if (isLiteral) runCatching { InetAddress.getByName(literal).address }.getOrNull() else null
        return when {
            bytes == null -> false
            bytes.size == IPV4_BYTES -> isPrivateIpv4(bytes)
            else -> isLocalIpv6(bytes)
        }
    }

    /** An address as compared and shown: no brackets, no IPv6 zone id, lower case. */
    fun normalizeHost(host: String): String =
        host
            .trim()
            .removePrefix("[")
            .removeSuffix("]")
            .substringBefore('%')
            .lowercase()

    /**
     * True when [a] and [b] name the same IP address once normalised, so "FE80::0:2" matches
     * "fe80::2%wlan0". Non-literals only match by equal text; nothing is resolved.
     */
    fun isSameHost(
        a: String,
        b: String,
    ): Boolean {
        val left = normalizeHost(a)
        val right = normalizeHost(b)
        if (left.isEmpty() || right.isEmpty()) return false
        val leftBytes = literalBytes(left)
        val rightBytes = literalBytes(right)
        return if (leftBytes != null && rightBytes != null) leftBytes.contentEquals(rightBytes) else left == right
    }

    private fun literalBytes(literal: String): ByteArray? {
        val isLiteral = HostValidator.isValidIpv4(literal) || HostValidator.isValidIpv6(literal)
        // Validated as a literal first, so this parses rather than resolving a hostname.
        return if (isLiteral) runCatching { InetAddress.getByName(literal).address }.getOrNull() else null
    }

    private fun isLocalWebUrl(uri: URI): Boolean {
        val defaultPort =
            when (uri.scheme?.lowercase()) {
                "http" -> HTTP_DEFAULT_PORT
                "https" -> HTTPS_DEFAULT_PORT
                else -> null
            }
        return defaultPort != null && lanHostOf(uri) != null && portOf(uri, defaultPort) != null
    }

    private fun parseUri(raw: String?): URI? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_URL_CHARS } ?: return null
        return runCatching { URI(trimmed) }.getOrNull()?.takeIf { it.isAbsolute && it.rawUserInfo == null }
    }

    /** The URL's host as a LAN literal; an IPv6 zone id ("%25wlan0" or "%wlan0") is dropped first. */
    private fun lanHostOf(uri: URI): String? {
        val host =
            uri.host
                ?.removePrefix("[")
                ?.removeSuffix("]")
                ?.substringBefore('%') ?: return null
        return host.takeIf(::isLanAddress)
    }

    private fun portOf(
        uri: URI,
        defaultPort: Int,
    ): Int? {
        val port = if (uri.port == -1) defaultPort else uri.port
        return port.takeIf { it in 1..MAX_PORT }
    }

    @Suppress("MagicNumber") // Address ranges are clearer as their literal octets.
    private fun isPrivateIpv4(bytes: ByteArray): Boolean {
        val first = bytes[0].toInt() and OCTET_MASK
        val second = bytes[1].toInt() and OCTET_MASK
        return first == 10 ||
            (first == 172 && second in 16..31) ||
            (first == 192 && second == 168) ||
            (first == 169 && second == 254)
    }

    @Suppress("MagicNumber") // Prefix masks are clearer as their literal values.
    private fun isLocalIpv6(bytes: ByteArray): Boolean {
        val first = bytes[0].toInt() and OCTET_MASK
        val second = bytes[1].toInt() and OCTET_MASK
        val uniqueLocal = (first and 0xfe) == 0xfc
        val linkLocal = first == 0xfe && (second and 0xc0) == 0x80
        return uniqueLocal || linkLocal
    }
}
