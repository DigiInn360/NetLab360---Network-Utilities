package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ErrorCode
import com.digiinn360.netlab.core.network.ErrorInfo
import com.digiinn360.netlab.core.network.HostValidator
import com.digiinn360.netlab.core.network.ping.PingHttpTarget
import com.digiinn360.netlab.core.network.ping.PingMethod

/**
 * Checks shared by every method. Payload size and TTL only shape an ICMP echo, so they are
 * checked for [PingMethod.ICMP] alone; TCP and HTTP ignore them.
 */
internal fun validatePingCommon(
    host: String,
    timeoutMs: Int,
    intervalMs: Int = 1_000,
    payloadBytes: Int = 56,
    ttl: Int = 64,
    method: PingMethod = PingMethod.ICMP,
): ErrorInfo? =
    when {
        host.isBlank() -> {
            validationError(ErrorCode.HOST_BLANK, "Host must not be empty")
        }

        !HostValidator.isValidHostname(host) -> {
            validationError(ErrorCode.HOST_INVALID, "Invalid host or IP address", host)
        }

        timeoutMs !in 100..30_000 -> {
            validationError(ErrorCode.TIMEOUT_OUT_OF_RANGE, "Timeout must be between 100 ms and 30 000 ms", 100, 30_000)
        }

        method == PingMethod.ICMP && payloadBytes !in 0..1472 -> {
            validationError(ErrorCode.PAYLOAD_OUT_OF_RANGE, "Payload size must be between 0 and 1472 bytes", 0, 1472)
        }

        method == PingMethod.ICMP && ttl !in 1..255 -> {
            validationError(ErrorCode.TTL_OUT_OF_RANGE, "TTL must be between 1 and 255", 1, 255)
        }

        intervalMs !in 100..10_000 -> {
            validationError(ErrorCode.INTERVAL_OUT_OF_RANGE, "Interval must be between 100 ms and 10 000 ms", 100, 10_000)
        }

        else -> {
            null
        }
    }

/** The host to resolve and validate, and for HTTP the URL to request. */
internal data class PingTarget(
    val host: String,
    val url: String?,
)

/** Splits the user's input into a host (and, for HTTP, a URL). Invalid input passes through for validation. */
internal fun pingTargetOf(
    input: String,
    method: PingMethod,
): PingTarget {
    if (method == PingMethod.HTTP) {
        PingHttpTarget.parse(input)?.let { return PingTarget(it.host, it.url) }
    }
    return PingTarget(HostValidator.normalize(input) ?: input.trim(), url = null)
}

/** Checks that only apply to one method: an HTTP URL that cannot be used, or a TCP port out of range. */
internal fun validatePingMethod(
    input: String,
    method: PingMethod,
    port: Int,
): ErrorInfo? =
    when {
        method == PingMethod.HTTP && PingHttpTarget.looksLikeUrl(input) && PingHttpTarget.parse(input) == null -> {
            validationError(ErrorCode.URL_INVALID, "URL must be an http:// or https:// address with a valid host")
        }

        method == PingMethod.TCP && port !in PingMethod.MIN_PORT..PingMethod.MAX_PORT -> {
            validationError(
                ErrorCode.PORT_OUT_OF_RANGE,
                "Port must be between ${PingMethod.MIN_PORT} and ${PingMethod.MAX_PORT}",
                port,
                PingMethod.MIN_PORT,
                PingMethod.MAX_PORT,
            )
        }

        else -> {
            null
        }
    }
