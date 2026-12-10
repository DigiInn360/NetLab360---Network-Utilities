package com.digiinn360.netlab.core.network.ping

import com.digiinn360.netlab.core.network.httprobe.engine.HttpEngine
import com.digiinn360.netlab.core.network.httprobe.engine.HttpEngineRequest
import com.digiinn360.netlab.core.network.httprobe.engine.OkHttpEngine
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.operation.OperationSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap

/**
 * HTTP ping: each reply is the time from sending an HTTP(S) request to receiving the response
 * headers (time to first response). The time includes the TCP connect and the TLS handshake but
 * excludes the DNS lookup, so HTTP and TCP replies are comparable. Every response, whatever its
 * status code, counts as a reply and carries [PingPacketResult.httpStatus]; the server answered.
 *
 * Requests use HEAD so no body is downloaded. A server that rejects HEAD (405 or 501) is asked
 * again with GET, and every later probe to that URL from this engine goes straight to GET,
 * including the one-probe requests of a continuous run; the body is never read. Redirects are
 * not followed: a 301 is the server's answer. The transport is the HTTP Probe's [HttpEngine],
 * which opens a fresh connection per call, so each reply includes the connect and TLS handshake.
 */
class HttpPingEngine(
    transportProvider: () -> HttpEngine = { OkHttpEngine() },
) : PingEngine {
    /** Uses the selected local network for local destinations, as the HTTP Probe does. */
    constructor(networkBinder: NetworkBinder) : this({ OkHttpEngine(networkBinder = networkBinder) })

    private val transport: HttpEngine by lazy(transportProvider)

    /** URLs whose server rejected HEAD; later probes to them use GET straight away. */
    private val headRejectedUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override val kind: PingEngineKind = PingEngineKind.HTTP
    override val isAvailable: Boolean = true

    override fun ping(request: PingRequest): Flow<PingPacketResult> =
        flow {
            val url = request.url ?: PingHttpTarget.defaultUrlFor(request.host)
            val probes =
                pingProbeFlow(request) { sequence ->
                    val method = if (url in headRejectedUrls) GET else HEAD
                    val first = probe(request, url, method, sequence)
                    if (method == HEAD && first.httpStatus?.let { it in HEAD_REJECTED } == true) {
                        headRejectedUrls.add(url)
                        probe(request, url, GET, sequence)
                    } else {
                        first
                    }
                }
            emitAll(probes)
        }.flowOn(Dispatchers.IO)

    override fun ping(
        request: PingRequest,
        session: OperationSession,
    ): Flow<PingPacketResult> = ping(request)

    @Suppress("TooGenericExceptionCaught")
    private suspend fun probe(
        request: PingRequest,
        url: String,
        method: String,
        sequence: Int,
    ): PingPacketResult {
        val template =
            PingPacketResult(
                sequence = sequence,
                host = request.host,
                rtTimeMs = null,
                status = PingStatus.ERROR,
                fromIp = request.resolvedIp,
            )
        val call =
            try {
                transport.newCall(
                    HttpEngineRequest(
                        url = url,
                        method = method,
                        headers = listOf("Cache-Control" to "no-cache"),
                        body = null,
                        timeoutMs = request.timeoutMs.coerceAtLeast(1),
                    ),
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // An unusable URL is not a network outcome: it ends the run as an error.
                return template.copy(errorMessage = e.message ?: e.javaClass.simpleName)
            }
        return try {
            val startedNs = System.nanoTime()
            val response = call.execute()
            val nowNs = System.nanoTime()
            runCatching { response.body?.close() }
            val timings = response.timings
            val ttfb = timings.ttfbMs?.takeIf { it >= 0 }
            val dns = timings.dnsMs?.takeIf { it >= 0 } ?: 0L
            template.copy(
                status = PingStatus.SUCCESS,
                // DNS is excluded so the time is comparable with a TCP connect to the resolved IP.
                rtTimeMs = ttfb?.let { (it - dns).coerceAtLeast(0L) } ?: elapsedMillis(startedNs, nowNs),
                rtTimeMicros = if (ttfb == null) elapsedMicros(startedNs, nowNs) else null,
                httpStatus = response.statusCode,
                httpMethod = method,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: InterruptedIOException) {
            // OkHttp reports both its call timeout and socket timeouts as InterruptedIOException.
            template.copy(status = PingStatus.TIMEOUT, errorMessage = e.message)
        } catch (e: IOException) {
            // Refused, reset, unroutable, or a failed TLS handshake: no HTTP answer.
            template.copy(status = PingStatus.UNREACHABLE, errorMessage = e.message ?: e.javaClass.simpleName)
        } catch (e: Exception) {
            template.copy(status = PingStatus.ERROR, errorMessage = e.message ?: e.javaClass.simpleName)
        } finally {
            runCatching { call.close() }
        }
    }

    internal companion object {
        const val HEAD = "HEAD"
        const val GET = "GET"
        private const val METHOD_NOT_ALLOWED = 405
        private const val NOT_IMPLEMENTED = 501
        val HEAD_REJECTED = setOf(METHOD_NOT_ALLOWED, NOT_IMPLEMENTED)
    }
}
