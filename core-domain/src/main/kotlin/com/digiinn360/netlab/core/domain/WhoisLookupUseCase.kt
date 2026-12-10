package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ErrorCode
import com.digiinn360.netlab.core.network.NetworkResult
import com.digiinn360.netlab.core.network.operation.OperationSession
import com.digiinn360.netlab.core.network.whois.WhoisHop
import com.digiinn360.netlab.core.network.whois.WhoisProtocol
import com.digiinn360.netlab.core.network.whois.WhoisQueryTypeDetector
import com.digiinn360.netlab.core.network.whois.WhoisRepository
import com.digiinn360.netlab.core.network.whois.WhoisResult
import kotlinx.coroutines.flow.SharedFlow

data class WhoisParams
    @JvmOverloads
    constructor(
        val query: String,
        val timeoutMs: Int = 10_000,
        val protocol: WhoisProtocol = WhoisProtocol.AUTO,
    )

class WhoisLookupUseCase(
    private val repository: WhoisRepository,
) {
    /** Live hop events emitted by the repository as the chain progresses. */
    val hopProgress: SharedFlow<WhoisHop> get() = repository.hopProgress

    suspend operator fun invoke(params: WhoisParams): NetworkResult<WhoisResult> = execute(params, null)

    suspend operator fun invoke(
        params: WhoisParams,
        operationSession: OperationSession,
    ): NetworkResult<WhoisResult> = execute(params, operationSession)

    private suspend fun execute(
        params: WhoisParams,
        operationSession: OperationSession?,
    ): NetworkResult<WhoisResult> {
        val query =
            WhoisQueryTypeDetector.normalize(params.query)
                ?: return NetworkResult.error(ErrorCode.WHOIS_INVALID_QUERY, "Enter a valid domain, IP address, or ASN without spaces")
        if (params.timeoutMs !in 500..30_000) {
            return NetworkResult.error(ErrorCode.TIMEOUT_OUT_OF_RANGE, "Timeout must be between 500 ms and 30 000 ms", args = listOf(500, 30_000))
        }
        return when {
            operationSession == null && params.protocol == WhoisProtocol.AUTO -> {
                repository.lookup(query.value, params.timeoutMs)
            }

            operationSession == null -> {
                repository.lookup(query.value, params.timeoutMs, params.protocol)
            }

            params.protocol == WhoisProtocol.AUTO -> {
                repository.lookup(query.value, params.timeoutMs, operationSession)
            }

            else -> {
                repository.lookup(query.value, params.timeoutMs, operationSession, params.protocol)
            }
        }
    }
}
