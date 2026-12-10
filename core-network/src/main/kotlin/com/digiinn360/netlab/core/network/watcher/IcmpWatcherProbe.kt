package com.digiinn360.netlab.core.network.watcher

import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingRepository
import com.digiinn360.netlab.core.network.ping.PingRequest
import com.digiinn360.netlab.core.network.ping.PingStatus
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.onEach
import kotlin.coroutines.cancellation.CancellationException

/**
 * Pings a target through the shared [PingRepository] (ICMP with the reachability fallback).
 * Up to [attempts] echoes are sent and the first reply counts, so one dropped packet does not mark
 * the target down and raise an alert.
 */
class IcmpWatcherProbe(
    private val pingRepository: PingRepository,
    private val attempts: Int = DEFAULT_ATTEMPTS,
    private val timeoutMs: Int = WATCH_TIMEOUT_MS / 2,
    private val intervalMs: Int = DEFAULT_INTERVAL_MS,
    private val wallClock: () -> Long = System::currentTimeMillis,
) : WatcherProbe {
    @Suppress("TooGenericExceptionCaught") // A failing engine is a down result, never a crash.
    override suspend fun check(target: WatchTarget): WatchCheck {
        val startedAt = wallClock()
        return try {
            var last: PingPacketResult? = null
            val request =
                PingRequest(
                    host = target.host,
                    count = attempts.coerceAtLeast(1),
                    timeoutMs = timeoutMs,
                    intervalMs = intervalMs,
                )
            val reply =
                pingRepository
                    .ping(request)
                    .onEach { last = it }
                    .firstOrNull { it.status == PingStatus.SUCCESS }
            if (reply != null) {
                WatchCheck(timestampMillis = startedAt, up = true, latencyMs = reply.rtTimeMs)
            } else {
                WatchCheck(timestampMillis = startedAt, up = false, failure = failureOf(last))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            WatchCheck(timestampMillis = startedAt, up = false, failure = WatchFailure.ERROR)
        }
    }

    companion object {
        const val DEFAULT_ATTEMPTS = 3
        const val DEFAULT_INTERVAL_MS = 500

        /** Failure code for the last packet of a run with no reply. Pure. */
        fun failureOf(packet: PingPacketResult?): WatchFailure =
            when {
                packet == null -> WatchFailure.ERROR
                packet.unresolvedHost -> WatchFailure.UNRESOLVED
                packet.status == PingStatus.TIMEOUT -> WatchFailure.TIMEOUT
                packet.status == PingStatus.UNREACHABLE -> WatchFailure.UNREACHABLE
                else -> WatchFailure.ERROR
            }
    }
}
