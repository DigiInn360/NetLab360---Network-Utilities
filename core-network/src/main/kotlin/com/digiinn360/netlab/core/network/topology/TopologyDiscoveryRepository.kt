package com.digiinn360.netlab.core.network.topology

import com.digiinn360.netlab.core.network.operation.OperationSession
import kotlinx.coroutines.flow.Flow

interface TopologyDiscoveryRepository {
    fun discover(params: TopologyParams): Flow<TopologyDiscoveryEvent>

    /** Caller-owned operation hook; implementations that have not adopted scoped operations
     * retain their legacy behavior through this default. */
    fun discover(
        params: TopologyParams,
        session: OperationSession,
    ): Flow<TopologyDiscoveryEvent> = discover(params)
}
