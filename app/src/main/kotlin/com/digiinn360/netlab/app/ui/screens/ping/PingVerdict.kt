package com.digiinn360.netlab.app.ui.screens.ping

import androidx.annotation.StringRes
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingStats

/** How a finished ping run reads to a person, from best to worst. */
enum class PingVerdictLevel { GOOD, FAIR, POOR, UNREACHABLE }

/** A one-line verdict and one next step, both string resources. */
data class PingVerdict(
    val level: PingVerdictLevel,
    @StringRes val headline: Int,
    @StringRes val advice: Int,
)

internal object PingVerdictThresholds {
    const val FAIR_LOSS_PERCENT = 0f
    const val POOR_LOSS_PERCENT = 2f
    const val FAIR_JITTER_MS = 10.0
    const val POOR_JITTER_MS = 30.0
    const val FAIR_AVG_MS = 100.0
    const val POOR_AVG_MS = 250.0
}

/** Delay and jitter limits for one method; loss limits are the same for every method. */
internal data class PingVerdictLimits(
    val fairAvgMs: Double,
    val poorAvgMs: Double,
    val fairJitterMs: Double,
    val poorJitterMs: Double,
    @StringRes val slowAdvice: Int,
)

/**
 * TCP and HTTP times include connection setup (and for HTTP the TLS handshake and the server's
 * own work), so they are judged against looser limits than an ICMP echo.
 */
@Suppress("MagicNumber")
internal fun pingVerdictLimits(method: PingMethod): PingVerdictLimits =
    when (method) {
        PingMethod.ICMP -> {
            PingVerdictLimits(
                fairAvgMs = PingVerdictThresholds.FAIR_AVG_MS,
                poorAvgMs = PingVerdictThresholds.POOR_AVG_MS,
                fairJitterMs = PingVerdictThresholds.FAIR_JITTER_MS,
                poorJitterMs = PingVerdictThresholds.POOR_JITTER_MS,
                slowAdvice = R.string.ping_verdict_slow_advice,
            )
        }

        PingMethod.TCP -> {
            PingVerdictLimits(
                fairAvgMs = 150.0,
                poorAvgMs = 350.0,
                fairJitterMs = 15.0,
                poorJitterMs = 40.0,
                slowAdvice = R.string.ping_method_tcp_verdict_slow_advice,
            )
        }

        PingMethod.HTTP -> {
            PingVerdictLimits(
                fairAvgMs = 300.0,
                poorAvgMs = 800.0,
                fairJitterMs = 50.0,
                poorJitterMs = 150.0,
                slowAdvice = R.string.ping_method_http_verdict_slow_advice,
            )
        }
    }

/**
 * Turns [stats] into a plain-language verdict. The unreachable wording and the delay limits follow
 * [method]: a closed TCP port or a silent web server needs different advice from a host that
 * blocks ICMP. For HTTP, a run where most of [packets] are 5xx replies is poor whatever its timing:
 * the server answers, but with errors. A run stopped early, or one with no probes sent, gets no
 * verdict: its numbers describe too little to judge.
 */
@Suppress("CyclomaticComplexMethod", "ReturnCount")
internal fun pingVerdict(
    stats: PingStats,
    interrupted: Boolean,
    method: PingMethod = PingMethod.ICMP,
    packets: List<PingPacketResult> = emptyList(),
): PingVerdict? {
    if (interrupted || stats.sent == 0) return null
    if (stats.received == 0) {
        return when (method) {
            PingMethod.ICMP -> {
                PingVerdict(
                    PingVerdictLevel.UNREACHABLE,
                    R.string.ping_verdict_unreachable,
                    R.string.ping_method_icmp_verdict_unreachable_advice,
                )
            }

            PingMethod.TCP -> {
                PingVerdict(
                    PingVerdictLevel.UNREACHABLE,
                    R.string.ping_method_tcp_verdict_unreachable,
                    R.string.ping_method_tcp_verdict_unreachable_advice,
                )
            }

            PingMethod.HTTP -> {
                PingVerdict(
                    PingVerdictLevel.UNREACHABLE,
                    R.string.ping_method_http_verdict_unreachable,
                    R.string.ping_method_http_verdict_unreachable_advice,
                )
            }
        }
    }
    if (method == PingMethod.HTTP && pingMostlyServerErrors(packets)) {
        return PingVerdict(
            PingVerdictLevel.POOR,
            R.string.ping_method_http_verdict_server_errors,
            R.string.ping_method_http_verdict_server_errors_advice,
        )
    }
    val t = PingVerdictThresholds
    val limits = pingVerdictLimits(method)
    return when {
        stats.lossPercent > t.POOR_LOSS_PERCENT -> {
            PingVerdict(PingVerdictLevel.POOR, R.string.ping_verdict_loss, R.string.ping_verdict_loss_advice)
        }

        stats.jitterMs > limits.poorJitterMs -> {
            PingVerdict(PingVerdictLevel.POOR, R.string.ping_verdict_jitter, R.string.ping_verdict_jitter_advice)
        }

        stats.avgMs > limits.poorAvgMs -> {
            PingVerdict(PingVerdictLevel.POOR, R.string.ping_verdict_slow, limits.slowAdvice)
        }

        stats.lossPercent > t.FAIR_LOSS_PERCENT ||
            stats.jitterMs > limits.fairJitterMs ||
            stats.avgMs > limits.fairAvgMs -> {
            PingVerdict(PingVerdictLevel.FAIR, R.string.ping_verdict_fair, R.string.ping_verdict_fair_advice)
        }

        else -> {
            PingVerdict(PingVerdictLevel.GOOD, R.string.ping_verdict_good, R.string.ping_verdict_good_advice)
        }
    }
}
