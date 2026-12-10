package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.operation.OperationSession
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingRepository
import com.digiinn360.netlab.core.network.ping.PingRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class ContinuousPingUseCase(
    private val repository: PingRepository,
) {
    operator fun invoke(params: ContinuousPingParams): Flow<PingFlowResult> = execute(params, session = null)

    operator fun invoke(
        params: ContinuousPingParams,
        session: OperationSession,
    ): Flow<PingFlowResult> = execute(params, session)

    // Default options still use the original call shape for one release.
    @Suppress("kotlin:S1874")
    private fun execute(
        params: ContinuousPingParams,
        session: OperationSession?,
    ): Flow<PingFlowResult> {
        val target = pingTargetOf(params.host, params.method)
        val trimmedHost = target.host
        val error =
            validatePingMethod(params.host, params.method, params.port) ?: validatePingCommon(
                trimmedHost,
                params.timeoutMs,
                params.intervalMs,
                params.payloadBytes,
                params.ttl,
                params.method,
            )
        if (error != null) return flow { emit(PingFlowResult.ValidationError(error)) }
        val defaultOptions =
            params.method == PingMethod.ICMP &&
                params.intervalMs == 1_000 && params.payloadBytes == 56 && params.ttl == 64
        val request =
            PingRequest(
                host = trimmedHost,
                count = 0,
                timeoutMs = params.timeoutMs,
                intervalMs = params.intervalMs,
                payloadBytes = params.payloadBytes,
                ttl = params.ttl,
                method = params.method,
                port = params.port,
                url = target.url,
            )
        val packets =
            when {
                session != null -> repository.continuousPing(request, session)
                defaultOptions -> repository.continuousPing(host = trimmedHost, timeoutMs = params.timeoutMs)
                else -> repository.continuousPing(request)
            }
        return packets
            .map { PingFlowResult.Packet(it) }
    }
}
