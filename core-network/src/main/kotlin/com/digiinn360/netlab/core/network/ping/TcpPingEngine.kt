package com.digiinn360.netlab.core.network.ping

import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.net.NetworkBindingSocketFactory
import com.digiinn360.netlab.core.network.operation.OperationSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * TCP ping: each reply is the time taken to complete a TCP handshake with
 * [PingRequest.resolvedIp]:[PingRequest.port]. The address is built before the clock starts, so
 * the time covers the connect alone and never a DNS lookup. The connection is closed straight away; no data is
 * sent. A refused or unroutable connect is reported as [PingStatus.UNREACHABLE] (the probe
 * counts as lost), a connect that does not finish within [PingRequest.timeoutMs] as
 * [PingStatus.TIMEOUT]. Only a failure that is not a network outcome is [PingStatus.ERROR].
 */
class TcpPingEngine(
    private val socketFactory: () -> Socket = { Socket() },
) : PingEngine {
    /** Sockets bind to the selected local network for local destinations, as the port scanner does. */
    constructor(networkBinder: NetworkBinder) : this({ NetworkBindingSocketFactory(networkBinder).createSocket() })

    override val kind: PingEngineKind = PingEngineKind.TCP
    override val isAvailable: Boolean = true

    override fun ping(request: PingRequest): Flow<PingPacketResult> = pingProbeFlow(request) { sequence -> probe(request, sequence) }.flowOn(Dispatchers.IO)

    override fun ping(
        request: PingRequest,
        session: OperationSession,
    ): Flow<PingPacketResult> = ping(request)

    @Suppress("TooGenericExceptionCaught")
    private suspend fun probe(
        request: PingRequest,
        sequence: Int,
    ): PingPacketResult {
        val ip = request.resolvedIp ?: request.host
        val template =
            PingPacketResult(
                sequence = sequence,
                host = request.host,
                rtTimeMs = null,
                status = PingStatus.ERROR,
                fromIp = ip,
            )
        val socket =
            try {
                socketFactory()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return template.copy(errorMessage = e.message ?: e.javaClass.simpleName)
            }
        return try {
            // Built before timing: a host name (no resolved IP) is looked up here, never inside
            // the measured connect.
            val address = InetSocketAddress(ip, request.port)
            val timeoutMs = request.timeoutMs.coerceAtLeast(1)
            val (startedNs, nowNs) =
                runClosingOnCancel(socket) {
                    val connectStartedNs = System.nanoTime()
                    socket.connect(address, timeoutMs)
                    connectStartedNs to System.nanoTime()
                }
            template.copy(
                status = PingStatus.SUCCESS,
                rtTimeMs = elapsedMillis(startedNs, nowNs),
                rtTimeMicros = elapsedMicros(startedNs, nowNs),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: InterruptedIOException) {
            // SocketTimeoutException is an InterruptedIOException.
            template.copy(status = PingStatus.TIMEOUT, errorMessage = e.message)
        } catch (e: ConnectException) {
            template.copy(status = PingStatus.UNREACHABLE, errorMessage = e.message ?: CONNECTION_REFUSED)
        } catch (e: IOException) {
            template.copy(status = PingStatus.UNREACHABLE, errorMessage = e.message ?: e.javaClass.simpleName)
        } catch (e: Exception) {
            template.copy(status = PingStatus.ERROR, errorMessage = e.message ?: e.javaClass.simpleName)
        } finally {
            runCatching { socket.close() }
        }
    }

    private companion object {
        const val CONNECTION_REFUSED = "Connection refused"
    }
}
