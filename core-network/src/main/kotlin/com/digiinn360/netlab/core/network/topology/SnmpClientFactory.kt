package com.digiinn360.netlab.core.network.topology

import com.digiinn360.netlab.core.network.operation.OperationSession

fun interface SnmpClientFactory {
    fun create(params: TopologyParams): SnmpClient

    /** Existing factories remain source-compatible; production factories can receive the run deadline. */
    fun create(
        params: TopologyParams,
        session: OperationSession,
    ): SnmpClient = create(params)
}
