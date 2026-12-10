package com.digiinn360.netlab.core.network.ping

import com.digiinn360.netlab.core.network.operation.OperationSession
import kotlinx.coroutines.flow.Flow

enum class PingEngineKind {
    ICMP,
    REACHABILITY,

    /** TCP connect timing ([PingMethod.TCP]). */
    TCP,

    /** HTTP(S) time-to-first-response ([PingMethod.HTTP]). */
    HTTP,
}

interface PingEngine {
    val kind: PingEngineKind
    val isAvailable: Boolean

    fun ping(request: PingRequest): Flow<PingPacketResult>

    /** Optional operation-aware probe path for engines with blocking resources. */
    fun ping(
        request: PingRequest,
        session: OperationSession,
    ): Flow<PingPacketResult> = ping(request)
}
