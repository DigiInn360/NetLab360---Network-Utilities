package com.digiinn360.netlab.core.network.watcher

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.PortUnreachableException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Runs one check of a target. Implementations never throw for network failures; they return a down check. */
fun interface WatcherProbe {
    suspend fun check(target: WatchTarget): WatchCheck
}

/** Sends each target to the probe for its [WatchMethod]. */
class MethodWatcherProbe(
    private val icmp: WatcherProbe,
    private val tcp: WatcherProbe,
    private val http: WatcherProbe,
) : WatcherProbe {
    override suspend fun check(target: WatchTarget): WatchCheck =
        when (target.method) {
            WatchMethod.ICMP -> icmp.check(target)
            WatchMethod.TCP -> tcp.check(target)
            WatchMethod.HTTP -> http.check(target)
        }
}

/** Maps a network exception to the failure code shown to the user. Pure. */
object WatchFailures {
    fun classify(error: Throwable): WatchFailure =
        when (error) {
            is UnknownHostException -> WatchFailure.UNRESOLVED
            is SocketTimeoutException -> WatchFailure.TIMEOUT
            is ConnectException -> WatchFailure.REFUSED
            is NoRouteToHostException, is PortUnreachableException -> WatchFailure.UNREACHABLE
            is SSLException -> WatchFailure.TLS
            else -> WatchFailure.ERROR
        }
}

/** Default per-check timeout. Long enough for a slow router, short enough to keep a sweep quick. */
const val WATCH_TIMEOUT_MS: Int = 5_000
