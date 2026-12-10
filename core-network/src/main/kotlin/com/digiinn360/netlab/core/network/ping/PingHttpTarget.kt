package com.digiinn360.netlab.core.network.ping

import com.digiinn360.netlab.core.network.HostValidator
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/**
 * The target of an HTTP ping: the [host] that is resolved and shown, and the [url] requested.
 * Input is either a plain host or IP (requested as `https://<host>/`) or an `http://` or
 * `https://` URL. URLs that carry credentials are refused so they are never sent or stored.
 */
data class PingHttpTarget(
    val host: String,
    val url: String,
) {
    companion object {
        private const val SCHEME_SEPARATOR = "://"
        private val SUPPORTED_SCHEMES = setOf("http", "https")

        /** True when [input] is written as a URL rather than a plain host. */
        fun looksLikeUrl(input: String): Boolean = input.contains(SCHEME_SEPARATOR)

        /** Parses [input]; null when it is neither a valid host nor a supported http(s) URL. */
        @Suppress("ReturnCount")
        fun parse(input: String): PingHttpTarget? {
            val text = input.trim()
            if (text.isEmpty()) return null
            if (!looksLikeUrl(text)) {
                val host = HostValidator.normalize(text) ?: return null
                return PingHttpTarget(host, defaultUrlFor(host))
            }
            val uri =
                try {
                    URI(text)
                } catch (_: URISyntaxException) {
                    return null
                }
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
            if (scheme !in SUPPORTED_SCHEMES) return null
            if (uri.rawUserInfo != null) return null
            val rawHost = uri.host ?: return null
            val host = HostValidator.normalize(rawHost.removePrefix("[").removeSuffix("]")) ?: return null
            if (uri.port != -1 && uri.port !in PingMethod.MIN_PORT..PingMethod.MAX_PORT) return null
            // Lower-case the scheme so every transport accepts it; the rest is sent as typed.
            val url = scheme + text.substring(text.indexOf(SCHEME_SEPARATOR))
            return PingHttpTarget(host, url)
        }

        /** `https://<host>/`, bracketing IPv6 literals. */
        fun defaultUrlFor(host: String): String {
            val urlHost = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
            return "https://$urlHost/"
        }
    }
}
