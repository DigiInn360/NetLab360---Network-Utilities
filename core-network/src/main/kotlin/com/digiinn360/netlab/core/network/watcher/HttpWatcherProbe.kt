package com.digiinn360.netlab.core.network.watcher

import com.digiinn360.netlab.core.network.MonotonicClock
import com.digiinn360.netlab.core.network.SystemMonotonicClock
import com.digiinn360.netlab.core.network.elapsedMillisSince
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlin.coroutines.cancellation.CancellationException

/**
 * Checks a URL with one GET. The target is up when the final status (redirects are followed
 * within the same scheme, as [HttpURLConnection] does) is inside the expected range and, when
 * [WatchTarget.bodyContains] is set, the first [maxBodyBytes] of the body contain that text
 * (case-insensitive). Latency is the time until the response headers arrived.
 */
class HttpWatcherProbe(
    private val timeoutMs: Int = WATCH_TIMEOUT_MS,
    private val maxBodyBytes: Int = DEFAULT_MAX_BODY_BYTES,
    private val clock: MonotonicClock = SystemMonotonicClock,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val openConnection: (String) -> HttpURLConnection = { url ->
        URI(url).toURL().openConnection() as HttpURLConnection
    },
) : WatcherProbe {
    @Suppress("TooGenericExceptionCaught") // Any request failure is a down result, never a crash.
    override suspend fun check(target: WatchTarget): WatchCheck {
        val startedAt = wallClock()
        return try {
            runInterruptible(dispatcher) { request(target, startedAt) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            WatchCheck(timestampMillis = startedAt, up = false, failure = WatchFailures.classify(error))
        }
    }

    private fun request(
        target: WatchTarget,
        startedAt: Long,
    ): WatchCheck {
        val connection = openConnection(target.url)
        try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "*/*")
            val start = clock.nowNanos()
            val status = connection.responseCode
            val latency = clock.elapsedMillisSince(start)
            val inRange = status in target.statusMin..target.statusMax
            val failure =
                when {
                    !inRange -> WatchFailure.HTTP_STATUS
                    target.bodyContains.isBlank() -> null
                    bodyContains(connection, status, target.bodyContains) -> null
                    else -> WatchFailure.BODY_MISMATCH
                }
            return WatchCheck(
                timestampMillis = startedAt,
                up = failure == null,
                latencyMs = latency,
                failure = failure,
                httpStatus = status,
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun bodyContains(
        connection: HttpURLConnection,
        status: Int,
        needle: String,
    ): Boolean {
        val stream =
            (if (status >= HttpURLConnection.HTTP_BAD_REQUEST) connection.errorStream else connection.inputStream)
                ?: return false
        val body = stream.use { readCapped(it, maxBodyBytes) }
        return String(body, Charsets.UTF_8).contains(needle.trim(), ignoreCase = true)
    }

    companion object {
        const val DEFAULT_MAX_BODY_BYTES = 256 * 1024
        private const val USER_AGENT = "NetLab360-Watcher"
        private const val BUFFER_SIZE = 8 * 1024

        /** Reads at most [limit] bytes from [input]. */
        internal fun readCapped(
            input: InputStream,
            limit: Int,
        ): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            var remaining = limit
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (read < 0) break
                out.write(buffer, 0, read)
                remaining -= read
            }
            return out.toByteArray()
        }
    }
}
