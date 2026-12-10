package com.digiinn360.netlab.app.ui.screens.ping

import androidx.annotation.StringRes
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.core.network.HostValidator
import com.digiinn360.netlab.core.network.ping.PingHttpTarget
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingStats
import com.digiinn360.netlab.core.network.ping.PingStatus
import java.util.Locale

/**
 * The settings a run was started with. Captured when the run starts, so editing the port, URL,
 * payload size or TTL during or after the run never changes how its result is described.
 *
 * @param port TCP port; null for ICMP and HTTP
 * @param url  HTTP URL requested; null for ICMP and TCP
 */
data class PingRunConfig(
    val method: PingMethod,
    val port: Int? = null,
    val url: String? = null,
    val payloadBytes: Int = PingViewModel.DEFAULT_PAYLOAD_BYTES,
    val ttl: Int = PingViewModel.DEFAULT_TTL,
)

/** Captures [PingRunConfig] from the form: [input] is the host field as typed. */
internal fun pingRunConfig(
    input: String,
    method: PingMethod,
    port: Int?,
    payloadBytes: Int,
    ttl: Int,
): PingRunConfig =
    PingRunConfig(
        method = method,
        port = port.takeIf { method == PingMethod.TCP },
        url = if (method == PingMethod.HTTP) PingHttpTarget.parse(input)?.url else null,
        payloadBytes = payloadBytes,
        ttl = ttl,
    )

/** A next method to try after a run that got no reply, with the host text to put in the field. */
data class PingSuggestion(
    val method: PingMethod,
    val port: Int?,
    val hostText: String,
)

@StringRes
internal fun PingSuggestion.labelRes(): Int =
    when (method) {
        PingMethod.HTTP -> R.string.ping_method_try_http
        else -> R.string.ping_method_try_tcp_443
    }

private const val HTTPS_PORT = 443
private const val HTTP_PORT = 80
private const val HTTP_ALT_PORT = 8080
private val WEB_PORTS = setOf(HTTP_PORT, HTTPS_PORT, HTTP_ALT_PORT)

/**
 * What to try next after a finished run that got no reply at all. An ICMP run suggests TCP on
 * port 443 (many hosts block ping but accept connections); a TCP run on a web port (80, 443,
 * 8080) suggests HTTP to the same host and port. A run stopped early suggests nothing.
 */
internal fun pingSuggestion(
    stats: PingStats,
    interrupted: Boolean,
    method: PingMethod,
    port: Int?,
    host: String,
): PingSuggestion? {
    if (interrupted || stats.sent == 0 || stats.received > 0) return null
    return when (method) {
        PingMethod.ICMP -> {
            PingSuggestion(PingMethod.TCP, HTTPS_PORT, host)
        }

        PingMethod.TCP -> {
            port?.takeIf { it in WEB_PORTS }?.let { webPort ->
                PingSuggestion(PingMethod.HTTP, port = null, hostText = httpTargetFor(host, webPort))
            }
        }

        PingMethod.HTTP -> {
            null
        }
    }
}

/** Port 443 keeps the plain host (HTTPS is the default); 80 and 8080 are asked over http://. */
private fun httpTargetFor(
    host: String,
    port: Int,
): String {
    val urlHost = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
    return when (port) {
        HTTPS_PORT -> host
        HTTP_PORT -> "http://$urlHost/"
        else -> "http://$urlHost:$port/"
    }
}

/**
 * Splits a pasted `host:port` or `[v6]:port` into its host (as typed) and port. Null when the
 * input carries no port, the port is out of range, or the host part is not a valid host. A bare
 * IPv6 address has several colons and is never split.
 */
@Suppress("ReturnCount")
internal fun pingSplitHostPort(input: String): Pair<String, Int>? {
    val text = input.trim()
    val host: String
    val portText: String
    if (text.startsWith("[")) {
        val close = text.indexOf("]:")
        if (close < 0) return null
        host = text.substring(1, close)
        portText = text.substring(close + 2)
    } else {
        if (text.count { it == ':' } != 1) return null
        host = text.substringBefore(':')
        portText = text.substringAfter(':')
    }
    if (portText.isEmpty() || !portText.all { it in '0'..'9' }) return null
    val port = pingPortOrNull(portText) ?: return null
    if (HostValidator.normalize(host) == null) return null
    return host to port
}

/** The HTTP method the run ended up using (GET once a server refused HEAD); null when unknown. */
internal fun pingHttpMethodOf(packets: List<PingPacketResult>): String? = packets.lastOrNull { it.httpMethod != null }?.httpMethod

private const val DEFAULT_HTTP_METHOD = "HEAD"

/** Short mono label of how a result was measured: "ICMP", "TCP · 443", "HTTP · HEAD". */
internal fun pingMethodChipText(
    method: PingMethod,
    port: Int?,
    httpMethod: String?,
): String =
    when (method) {
        PingMethod.ICMP -> "ICMP"
        PingMethod.TCP -> port?.let { "TCP · $it" } ?: "TCP"
        PingMethod.HTTP -> "HTTP · ${httpMethod ?: DEFAULT_HTTP_METHOD}"
    }

/** Label of the method set in the form, for the stale-result line: "ICMP", "TCP · 443", "HTTP". */
internal fun pingMethodTargetText(
    method: PingMethod,
    port: Int?,
): String = if (method == PingMethod.HTTP) "HTTP" else pingMethodChipText(method, port, httpMethod = null)

/**
 * True when the method (or, for TCP, the port) in the form no longer matches the one the shown
 * result was measured with, so the result is labelled as the previous one.
 */
internal fun pingMethodChanged(
    config: PingRunConfig,
    method: PingMethod,
    portText: String,
): Boolean = config.method != method || (method == PingMethod.TCP && config.port != pingPortOrNull(portText))

private const val HTTP_OK = 200
private const val HTTP_MOVED = 301
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_UNAVAILABLE = 503
private val HTTP_INFORMATIONAL = 100..199
private val HTTP_SUCCESS = 200..299
private val HTTP_REDIRECT = 300..399
private val HTTP_CLIENT_ERROR = 400..499
internal val HTTP_SERVER_ERROR = 500..599

/** Short phrase for an HTTP status code: the common codes by name, any other by its class. */
@StringRes
internal fun httpStatusPhraseRes(code: Int): Int =
    when (code) {
        HTTP_OK -> R.string.ping_http_status_ok
        HTTP_MOVED -> R.string.ping_http_status_moved
        HTTP_FORBIDDEN -> R.string.ping_http_status_forbidden
        HTTP_NOT_FOUND -> R.string.ping_http_status_not_found
        HTTP_UNAVAILABLE -> R.string.ping_http_status_unavailable
        in HTTP_INFORMATIONAL -> R.string.ping_http_status_informational
        in HTTP_SUCCESS -> R.string.ping_http_status_success
        in HTTP_REDIRECT -> R.string.ping_http_status_redirect
        in HTTP_CLIENT_ERROR -> R.string.ping_http_status_client_error
        else -> R.string.ping_http_status_server_error
    }

/** Colour role of a status badge: 2xx healthy (tertiary), 1xx/3xx neutral (primary), 4xx/5xx error. */
enum class PingHttpStatusTone { HEALTHY, NEUTRAL, ERROR }

internal fun httpStatusTone(code: Int): PingHttpStatusTone =
    when {
        code >= HTTP_CLIENT_ERROR.first -> PingHttpStatusTone.ERROR
        code in HTTP_SUCCESS -> PingHttpStatusTone.HEALTHY
        else -> PingHttpStatusTone.NEUTRAL
    }

/** "200 ×9 · 503 ×1": status codes of the replies, most frequent first; null when there are none. */
internal fun pingHttpStatusMix(packets: List<PingPacketResult>): String? {
    val counts =
        packets
            .filter { it.status == PingStatus.SUCCESS }
            .mapNotNull { it.httpStatus }
            .groupingBy { it }
            .eachCount()
    if (counts.isEmpty()) return null
    return counts.entries
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
        .joinToString(" · ") { "${it.key} ×${it.value}" }
}

/** True when more than half of the HTTP replies are 5xx server errors. */
internal fun pingMostlyServerErrors(packets: List<PingPacketResult>): Boolean {
    val codes = packets.filter { it.status == PingStatus.SUCCESS }.mapNotNull { it.httpStatus }
    return codes.isNotEmpty() && codes.count { it in HTTP_SERVER_ERROR } * 2 > codes.size
}

private const val MICROS_PER_MILLI = 1_000.0

/** Reply time for the raw output and CSV: three decimals from the microsecond time when known. */
internal fun pingRawRtt(packet: PingPacketResult): String =
    packet.rtTimeMicros?.let { String.format(Locale.ROOT, "%.3f", it / MICROS_PER_MILLI) }
        ?: packet.rtTimeMs?.toString().orEmpty()

/**
 * Reply time for a packet row: whole milliseconds from 1 ms up; below that two decimals when the
 * microsecond time is known. Null means "below 1 ms" with no finer figure.
 */
internal fun pingRowRtt(
    rtTimeMs: Long?,
    rtTimeMicros: Int?,
    locale: Locale = Locale.getDefault(),
): String? =
    when {
        rtTimeMs == null -> null
        rtTimeMs >= 1L -> rtTimeMs.toString()
        rtTimeMicros != null && rtTimeMicros > 0 -> String.format(locale, "%.2f", rtTimeMicros / MICROS_PER_MILLI)
        else -> null
    }
