package com.digiinn360.netlab.core.network.watcher

/** How a watched target is checked. */
enum class WatchMethod {
    /** One ICMP echo (falls back to the platform reachability probe like the Ping tool). */
    ICMP,

    /** A TCP connect to [WatchTarget.port]. */
    TCP,

    /** An HTTP(S) GET of [WatchTarget.url], judged by status range and optional body text. */
    HTTP,
}

/**
 * The check intervals a user can pick. Background checks cannot run more often than
 * [BACKGROUND_FLOOR_MINUTES]; shorter intervals only apply while the Watcher screen is open.
 */
enum class WatchInterval(
    val minutes: Int,
) {
    ONE_MINUTE(1),
    FIVE_MINUTES(5),
    FIFTEEN_MINUTES(15),
    THIRTY_MINUTES(30),
    SIXTY_MINUTES(60),
    ;

    val millis: Long get() = minutes * MILLIS_PER_MINUTE

    /** True when this interval is shorter than the background floor, so it holds only on screen. */
    val foregroundOnly: Boolean get() = minutes < BACKGROUND_FLOOR_MINUTES

    companion object {
        /** Android runs periodic background work at most this often. */
        const val BACKGROUND_FLOOR_MINUTES = 15

        val DEFAULT = FIFTEEN_MINUTES

        /** The interval with [minutes], or [DEFAULT] for a value that is not offered. */
        fun fromMinutes(minutes: Int): WatchInterval = entries.firstOrNull { it.minutes == minutes } ?: DEFAULT
    }
}

private const val MILLIS_PER_MINUTE = 60_000L

/** Why a check failed. Kept as a stable code so the UI can localise it. */
enum class WatchFailure {
    /** No answer before the timeout. */
    TIMEOUT,

    /** The host answered and refused the connection. */
    REFUSED,

    /** The host name did not resolve. */
    UNRESOLVED,

    /** The network reported the host as unreachable. */
    UNREACHABLE,

    /** HTTP answered with a status outside the expected range. */
    HTTP_STATUS,

    /** HTTP answered in range but the body did not contain the expected text. */
    BODY_MISMATCH,

    /** TLS handshake or certificate failure. */
    TLS,

    /** Any other I/O failure. */
    ERROR,
}

/** Whether a target is currently up, down, or has never been checked. */
enum class WatchState { UP, DOWN, UNKNOWN }

/** A state flip worth telling the user about. */
enum class WatchTransition { WENT_DOWN, CAME_UP }

/**
 * One check result.
 *
 * @param timestampMillis wall-clock time of the check (epoch millis)
 * @param up whether the target passed
 * @param latencyMs round-trip / connect / response time; null when the check failed before timing
 * @param failure why the check failed; null when [up]
 * @param httpStatus status code for HTTP checks that got a response
 */
data class WatchCheck(
    val timestampMillis: Long,
    val up: Boolean,
    val latencyMs: Long? = null,
    val failure: WatchFailure? = null,
    val httpStatus: Int? = null,
)

/**
 * A watched resource and its recent history.
 *
 * [host] is always the bare host (for HTTP targets it is the URL's host), so the target can be
 * handed to other tools. [port] is used by TCP targets, [url], [statusMin], [statusMax] and
 * [bodyContains] by HTTP targets. [alertsEnabled] mutes notifications for this target while it
 * keeps being checked and its history kept.
 */
data class WatchTarget(
    val id: String,
    val name: String,
    val host: String,
    val method: WatchMethod,
    val port: Int = DEFAULT_TCP_PORT,
    val url: String = "",
    val statusMin: Int = DEFAULT_STATUS_MIN,
    val statusMax: Int = DEFAULT_STATUS_MAX,
    val bodyContains: String = "",
    val interval: WatchInterval = WatchInterval.DEFAULT,
    val enabled: Boolean = true,
    val history: List<WatchCheck> = emptyList(),
    val alertsEnabled: Boolean = true,
) {
    /** Name to show: the user's name, or the host when unnamed. */
    val displayName: String get() = name.ifBlank { host }

    val lastCheck: WatchCheck? get() = history.lastOrNull()

    companion object {
        const val DEFAULT_TCP_PORT = 443
        const val DEFAULT_STATUS_MIN = 200
        const val DEFAULT_STATUS_MAX = 399

        /** Most checks kept per target, enough for the sparkline and a meaningful uptime. */
        const val MAX_HISTORY = 50
    }
}
