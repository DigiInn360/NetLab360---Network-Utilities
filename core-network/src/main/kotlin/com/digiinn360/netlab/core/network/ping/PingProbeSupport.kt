package com.digiinn360.netlab.core.network.ping

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

private const val NANOS_PER_MICRO = 1_000L
private const val NANOS_PER_MILLI = 1_000_000L

/**
 * Emits one packet per sequence number, [PingRequest.count] times ([PingRequest.count] == 0 runs
 * until cancelled), waiting [PingRequest.intervalMs] between probes. Mirrors the loop of
 * [ReachabilityPingEngine] so every method honours count, interval and cancellation alike.
 */
internal fun pingProbeFlow(
    request: PingRequest,
    probe: suspend (sequence: Int) -> PingPacketResult,
): Flow<PingPacketResult> =
    flow {
        var sequence = 1
        while (request.count == 0 || sequence <= request.count) {
            emit(probe(sequence))
            if (request.count == 0 || sequence < request.count) {
                delay(request.intervalMs.toLong().coerceAtLeast(0L))
            }
            sequence++
        }
    }

/**
 * Runs a blocking network call on the IO dispatcher. Socket connects ignore thread interruption,
 * so cancellation also closes [closeable], which makes the blocked call fail at once.
 */
internal suspend fun <T> runClosingOnCancel(
    closeable: AutoCloseable,
    block: () -> T,
): T =
    coroutineScope {
        val closer =
            launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    runCatching { closeable.close() }
                }
            }
        try {
            runInterruptible(Dispatchers.IO) { block() }
        } finally {
            closer.cancel()
        }
    }

internal fun elapsedMillis(
    startedNanos: Long,
    nowNanos: Long = System.nanoTime(),
): Long = ((nowNanos - startedNanos) / NANOS_PER_MILLI).coerceAtLeast(0L)

internal fun elapsedMicros(
    startedNanos: Long,
    nowNanos: Long = System.nanoTime(),
): Int = ((nowNanos - startedNanos) / NANOS_PER_MICRO).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
