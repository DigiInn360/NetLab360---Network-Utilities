package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ErrorCode
import com.digiinn360.netlab.core.network.operation.OperationSession
import com.digiinn360.netlab.core.network.ping.PingEngineKind
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingRepository
import com.digiinn360.netlab.core.network.ping.PingRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class PingUseCase(
    private val repository: PingRepository,
) {
    val lastEngineUsed: StateFlow<PingEngineKind?>? get() = repository.lastEngineUsed

    operator fun invoke(params: PingParams): Flow<PingFlowResult> = execute(params, session = null)

    operator fun invoke(
        params: PingParams,
        session: OperationSession,
    ): Flow<PingFlowResult> = execute(params, session)

    // Default options still use the original call shape for one release.
    @Suppress("kotlin:S1874")
    private fun execute(
        params: PingParams,
        session: OperationSession?,
    ): Flow<PingFlowResult> {
        val target = pingTargetOf(params.host, params.method)
        val trimmedHost = target.host

        val errorInfo =
            validatePingMethod(params.host, params.method, params.port) ?: validatePingCommon(
                trimmedHost,
                params.timeoutMs,
                params.intervalMs,
                params.payloadBytes,
                params.ttl,
                params.method,
            )
                ?: if (params.count !in 1..100) {
                    validationError(
                        ErrorCode.COUNT_OUT_OF_RANGE,
                        "Count must be between 1 and 100",
                        1,
                        100,
                    )
                } else {
                    null
                }

        if (errorInfo != null) {
            return flow { emit(PingFlowResult.ValidationError(errorInfo)) }
        }

        val defaultOptions =
            params.method == PingMethod.ICMP &&
                params.intervalMs == 1_000 && params.payloadBytes == 56 && params.ttl == 64
        val request =
            PingRequest(
                host = trimmedHost,
                count = params.count,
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
                session != null -> {
                    repository.ping(request, session)
                }

                defaultOptions -> {
                    // Keep the old call shape for one release so existing integrations
                    // and callers compiled against the original repository API continue
                    // to work while advanced options use PingRequest below.
                    repository.ping(trimmedHost, params.count, params.timeoutMs)
                }

                else -> {
                    repository.ping(request)
                }
            }
        return packets
            .map { PingFlowResult.Packet(it) }
    }
}
