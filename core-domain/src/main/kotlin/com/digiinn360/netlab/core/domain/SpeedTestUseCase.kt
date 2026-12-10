package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.operation.OperationSession
import com.digiinn360.netlab.core.network.speedtest.SpeedTestConfig
import com.digiinn360.netlab.core.network.speedtest.SpeedTestEvent
import com.digiinn360.netlab.core.network.speedtest.SpeedTestRepository
import kotlinx.coroutines.flow.Flow

/** Orchestrates a full latency/download/upload speed test run. */
class SpeedTestUseCase(
    private val repository: SpeedTestRepository,
) {
    operator fun invoke(): Flow<SpeedTestEvent> = repository.runSpeedTest()

    operator fun invoke(operationSession: OperationSession): Flow<SpeedTestEvent> = repository.runSpeedTest(operationSession)

    operator fun invoke(
        operationSession: OperationSession,
        config: SpeedTestConfig,
    ): Flow<SpeedTestEvent> = repository.runSpeedTest(operationSession, config)
}
