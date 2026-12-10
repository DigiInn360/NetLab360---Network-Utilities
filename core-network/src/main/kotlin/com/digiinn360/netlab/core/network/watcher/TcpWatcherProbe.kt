package com.digiinn360.netlab.core.network.watcher

import com.digiinn360.netlab.core.network.MonotonicClock
import com.digiinn360.netlab.core.network.SystemMonotonicClock
import com.digiinn360.netlab.core.network.elapsedMillisSince
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.net.NoOpNetworkBinder
import com.digiinn360.netlab.core.network.net.newTcpSocket
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Checks that a TCP port accepts connections. The latency is the connect time only; name
 * resolution happens first and is not counted. LAN destinations are bound to the selected local
 * network through [binder], like the Port Scanner.
 *
 * The platform resolver ignores thread interrupts, so the lookup runs detached and is awaited for
 * at most [timeoutMs]: a stuck lookup becomes a TIMEOUT and cancelling the check returns at once.
 */
class TcpWatcherProbe(
    private val binder: NetworkBinder = NoOpNetworkBinder,
    private val timeoutMs: Int = WATCH_TIMEOUT_MS,
    private val clock: MonotonicClock = SystemMonotonicClock,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val resolve: (String) -> InetAddress = InetAddress::getByName,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : WatcherProbe {
    /** Owns detached lookups; a failed one must not cancel the others. */
    private val lookupScope = CoroutineScope(SupervisorJob() + dispatcher)

    @Suppress("TooGenericExceptionCaught") // Any connect failure is a down result, never a crash.
    override suspend fun check(target: WatchTarget): WatchCheck {
        val startedAt = wallClock()
        return try {
            val address = resolveBounded(target.host)
            val latency =
                runInterruptible(dispatcher) {
                    val ip = address.hostAddress
                    binder.newTcpSocket(ip) { Socket() }.use { socket ->
                        val start = clock.nowNanos()
                        socket.connect(InetSocketAddress(address, target.port), timeoutMs)
                        clock.elapsedMillisSince(start)
                    }
                }
            WatchCheck(timestampMillis = startedAt, up = true, latencyMs = latency)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            WatchCheck(timestampMillis = startedAt, up = false, failure = WatchFailures.classify(error))
        }
    }

    /**
     * Resolves [host] within [timeoutMs]. The lookup is not a child of the caller, so leaving early
     * (timeout or cancellation) does not wait for the blocked resolver thread.
     */
    private suspend fun resolveBounded(host: String): InetAddress {
        val lookup = lookupScope.async { resolve(host) }
        return try {
            // Timed on the probe's dispatcher so the bound is wall-clock time, like the lookup.
            withContext(dispatcher) { withTimeoutOrNull(timeoutMs.toLong()) { lookup.await() } }
                ?: throw SocketTimeoutException("Name lookup for $host timed out")
        } finally {
            lookup.cancel()
        }
    }
}
