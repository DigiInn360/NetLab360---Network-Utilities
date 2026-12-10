package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.HostValidator
import com.digiinn360.netlab.core.network.watcher.WatchInterval
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import java.net.URI
import java.net.URISyntaxException

/** The add/edit form for a watched target, as typed. Every field stays text until it is saved. */
data class WatchTargetDraft(
    val name: String = "",
    val method: WatchMethod = WatchMethod.ICMP,
    val host: String = "",
    val port: String = WatchTarget.DEFAULT_TCP_PORT.toString(),
    val url: String = "",
    val statusMin: String = WatchTarget.DEFAULT_STATUS_MIN.toString(),
    val statusMax: String = WatchTarget.DEFAULT_STATUS_MAX.toString(),
    val bodyContains: String = "",
    val interval: WatchInterval = WatchInterval.DEFAULT,
    val enabled: Boolean = true,
    /** Not shown in the form; carried through so editing keeps a muted target muted. */
    val alertsEnabled: Boolean = true,
)

/** Why a draft cannot be saved yet. Each maps to one inline message. */
enum class WatchDraftProblem {
    HOST_BLANK,
    HOST_INVALID,
    PORT_INVALID,
    URL_BLANK,
    URL_INVALID,
    STATUS_RANGE_INVALID,
}

/** Pure validation and conversion between [WatchTargetDraft] and [WatchTarget]. */
object WatchDraftValidator {
    const val MAX_NAME_LENGTH = 40
    const val MAX_BODY_TEXT_LENGTH = 200
    private const val MIN_PORT = 1
    private const val MAX_PORT = 65_535
    private const val MIN_STATUS = 100
    private const val MAX_STATUS = 599

    /** Problems in [draft] for its method; empty when it can be saved. */
    fun problems(draft: WatchTargetDraft): Set<WatchDraftProblem> =
        buildSet {
            when (draft.method) {
                WatchMethod.ICMP -> {
                    hostProblem(draft.host)?.let { add(it) }
                }

                WatchMethod.TCP -> {
                    hostProblem(draft.host)?.let { add(it) }
                    if (parsePort(draft.port) == null) add(WatchDraftProblem.PORT_INVALID)
                }

                WatchMethod.HTTP -> {
                    when {
                        draft.url.isBlank() -> add(WatchDraftProblem.URL_BLANK)
                        normalizeUrl(draft.url) == null -> add(WatchDraftProblem.URL_INVALID)
                    }
                    if (statusRange(draft.statusMin, draft.statusMax) == null) {
                        add(WatchDraftProblem.STATUS_RANGE_INVALID)
                    }
                }
            }
        }

    /**
     * Builds the target for [draft], or null when it has problems. [id] identifies the target;
     * [history] is carried over by the caller when editing.
     */
    fun toTarget(
        draft: WatchTargetDraft,
        id: String,
    ): WatchTarget? {
        if (problems(draft).isNotEmpty()) return null
        val name = sanitizeName(draft.name)
        return when (draft.method) {
            WatchMethod.ICMP -> {
                WatchTarget(
                    id = id,
                    name = name,
                    host = HostValidator.normalize(draft.host) ?: return null,
                    method = WatchMethod.ICMP,
                    interval = draft.interval,
                    enabled = draft.enabled,
                    alertsEnabled = draft.alertsEnabled,
                )
            }

            WatchMethod.TCP -> {
                WatchTarget(
                    id = id,
                    name = name,
                    host = HostValidator.normalize(draft.host) ?: return null,
                    method = WatchMethod.TCP,
                    port = parsePort(draft.port) ?: return null,
                    interval = draft.interval,
                    enabled = draft.enabled,
                    alertsEnabled = draft.alertsEnabled,
                )
            }

            WatchMethod.HTTP -> {
                val url = normalizeUrl(draft.url) ?: return null
                val range = statusRange(draft.statusMin, draft.statusMax) ?: return null
                WatchTarget(
                    id = id,
                    name = name,
                    host = urlHost(url) ?: return null,
                    method = WatchMethod.HTTP,
                    url = url,
                    statusMin = range.first,
                    statusMax = range.last,
                    bodyContains = draft.bodyContains.trim().take(MAX_BODY_TEXT_LENGTH),
                    interval = draft.interval,
                    enabled = draft.enabled,
                    alertsEnabled = draft.alertsEnabled,
                )
            }
        }
    }

    /** The form for editing [target]. */
    fun fromTarget(target: WatchTarget): WatchTargetDraft =
        WatchTargetDraft(
            name = target.name,
            method = target.method,
            host = if (target.method == WatchMethod.HTTP) "" else target.host,
            port = target.port.toString(),
            url = target.url,
            statusMin = target.statusMin.toString(),
            statusMax = target.statusMax.toString(),
            bodyContains = target.bodyContains,
            interval = target.interval,
            enabled = target.enabled,
            alertsEnabled = target.alertsEnabled,
        )

    /**
     * The URL a user meant: trimmed, `https://` added when no scheme was typed, and only http or
     * https with a valid host accepted. URLs carrying user info (`user:pass@`) are refused: the
     * credentials would be stored in plain text and shown on screen. Null when it is not usable.
     */
    fun normalizeUrl(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val uri =
            try {
                URI(withScheme)
            } catch (_: URISyntaxException) {
                return null
            }
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) return null
        val host = uri.host?.removePrefix("[")?.removeSuffix("]") ?: return null
        if (HostValidator.normalize(host) == null) return null
        if (uri.port != -1 && uri.port !in MIN_PORT..MAX_PORT) return null
        return withScheme
    }

    /** The bare host of a normalised URL. */
    fun urlHost(url: String): String? =
        try {
            URI(url)
                .host
                ?.removePrefix("[")
                ?.removeSuffix("]")
                ?.let(HostValidator::normalize)
        } catch (_: URISyntaxException) {
            null
        }

    fun parsePort(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in MIN_PORT..MAX_PORT }

    /** The expected status range, or null when either end is not a status code or min > max. */
    fun statusRange(
        min: String,
        max: String,
    ): IntRange? {
        val low = min.trim().toIntOrNull()?.takeIf { it in MIN_STATUS..MAX_STATUS } ?: return null
        val high = max.trim().toIntOrNull()?.takeIf { it in MIN_STATUS..MAX_STATUS } ?: return null
        return if (low <= high) low..high else null
    }

    fun sanitizeName(name: String): String =
        name
            .map { if (it == '\t' || it == '\n' || it == '\r') ' ' else it }
            .joinToString("")
            .trim()
            .take(MAX_NAME_LENGTH)

    private fun hostProblem(host: String): WatchDraftProblem? =
        when {
            host.isBlank() -> WatchDraftProblem.HOST_BLANK
            HostValidator.normalize(host) == null -> WatchDraftProblem.HOST_INVALID
            else -> null
        }
}
