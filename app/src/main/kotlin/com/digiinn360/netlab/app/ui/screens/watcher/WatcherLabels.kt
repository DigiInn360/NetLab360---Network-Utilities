package com.digiinn360.netlab.app.ui.screens.watcher

import android.content.res.Resources
import androidx.annotation.StringRes
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.core.domain.WatchDraftProblem
import com.digiinn360.netlab.core.network.watcher.WatchCheck
import com.digiinn360.netlab.core.network.watcher.WatchFailure
import com.digiinn360.netlab.core.network.watcher.WatchInterval
import com.digiinn360.netlab.core.network.watcher.WatchMethod

/** String resources for Watcher enums, shared by the screen and the notification. */
@StringRes
internal fun WatchMethod.labelRes(): Int =
    when (this) {
        WatchMethod.ICMP -> R.string.watcher_method_icmp
        WatchMethod.TCP -> R.string.watcher_method_tcp
        WatchMethod.HTTP -> R.string.watcher_method_http
    }

@StringRes
internal fun WatchInterval.labelRes(): Int =
    when (this) {
        WatchInterval.ONE_MINUTE -> R.string.watcher_interval_1
        WatchInterval.FIVE_MINUTES -> R.string.watcher_interval_5
        WatchInterval.FIFTEEN_MINUTES -> R.string.watcher_interval_15
        WatchInterval.THIRTY_MINUTES -> R.string.watcher_interval_30
        WatchInterval.SIXTY_MINUTES -> R.string.watcher_interval_60
    }

@StringRes
internal fun WatchDraftProblem.messageRes(): Int =
    when (this) {
        WatchDraftProblem.HOST_BLANK -> R.string.watcher_problem_host_blank
        WatchDraftProblem.HOST_INVALID -> R.string.watcher_problem_host_invalid
        WatchDraftProblem.PORT_INVALID -> R.string.watcher_problem_port_invalid
        WatchDraftProblem.URL_BLANK -> R.string.watcher_problem_url_blank
        WatchDraftProblem.URL_INVALID -> R.string.watcher_problem_url_invalid
        WatchDraftProblem.STATUS_RANGE_INVALID -> R.string.watcher_problem_status_invalid
    }

/** Plain-language reason for a failed [check]; works outside composition (notifications). */
internal fun failureText(
    resources: Resources,
    check: WatchCheck,
): String =
    when (check.failure) {
        WatchFailure.TIMEOUT -> {
            resources.getString(R.string.watcher_failure_timeout)
        }

        WatchFailure.REFUSED -> {
            resources.getString(R.string.watcher_failure_refused)
        }

        WatchFailure.UNRESOLVED -> {
            resources.getString(R.string.watcher_failure_unresolved)
        }

        WatchFailure.UNREACHABLE -> {
            resources.getString(R.string.watcher_failure_unreachable)
        }

        WatchFailure.HTTP_STATUS -> {
            check.httpStatus?.let { resources.getString(R.string.watcher_failure_http_status, it) }
                ?: resources.getString(R.string.watcher_failure_http_status_unknown)
        }

        WatchFailure.BODY_MISMATCH -> {
            resources.getString(R.string.watcher_failure_body)
        }

        WatchFailure.TLS -> {
            resources.getString(R.string.watcher_failure_tls)
        }

        WatchFailure.ERROR, null -> {
            resources.getString(R.string.watcher_failure_error)
        }
    }

/** How long ago [thenMillis] was, as a short phrase such as "2 min ago". */
internal fun relativeTimeText(
    resources: Resources,
    thenMillis: Long,
    nowMillis: Long,
): String {
    val minutes = ((nowMillis - thenMillis).coerceAtLeast(0L) / MILLIS_PER_MINUTE).toInt()
    val hours = minutes / MINUTES_PER_HOUR
    val days = hours / HOURS_PER_DAY
    return when {
        minutes < 1 -> resources.getString(R.string.watcher_time_just_now)
        hours < 1 -> resources.getQuantityString(R.plurals.watcher_time_minutes_ago, minutes, minutes)
        days < 1 -> resources.getQuantityString(R.plurals.watcher_time_hours_ago, hours, hours)
        else -> resources.getQuantityString(R.plurals.watcher_time_days_ago, days, days)
    }
}

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24
