package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.mdns.MdnsOperation
import com.digiinn360.netlab.core.network.mdns.MdnsRepository
import com.digiinn360.netlab.core.network.mdns.MdnsUpdate
import com.digiinn360.netlab.core.network.operation.OperationSession
import kotlinx.coroutines.flow.Flow

class MdnsDiscoveryUseCase(
    private val repository: MdnsRepository,
) {
    operator fun invoke(timeoutMs: Long = 8_000L): Flow<MdnsUpdate> = repository.discover(MdnsOperation.requireValidScanDuration(timeoutMs))

    operator fun invoke(
        timeoutMs: Long,
        operationSession: OperationSession,
    ): Flow<MdnsUpdate> = repository.discover(MdnsOperation.requireValidScanDuration(timeoutMs), operationSession)
}
