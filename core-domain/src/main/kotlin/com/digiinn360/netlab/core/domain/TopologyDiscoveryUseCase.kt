package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ErrorCode
import com.digiinn360.netlab.core.network.ErrorInfo
import com.digiinn360.netlab.core.network.HostValidator
import com.digiinn360.netlab.core.network.operation.OperationSession
import com.digiinn360.netlab.core.network.topology.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class TopologyDiscoveryUseCase(
    private val repository: TopologyDiscoveryRepository,
) {
    operator fun invoke(params: TopologyParams): Flow<TopologyDiscoveryEvent> {
        val validation = TopologyParamsValidator.validate(params)
        if (!validation.isValid) {
            return flow {
                emit(TopologyDiscoveryEvent.Error(validation.errors))
            }
        }
        val normalizedTarget =
            HostValidator.normalize(params.targetIp)
                ?: return flow {
                    emit(
                        TopologyDiscoveryEvent.Error(
                            listOf(
                                ErrorInfo(
                                    ErrorCode.HOST_INVALID,
                                    args = listOf(params.targetIp),
                                    developerMessage = "Target IP or hostname must be valid",
                                ),
                            ),
                        ),
                    )
                }
        return repository.discover(params.copy(targetIp = normalizedTarget))
    }

    operator fun invoke(
        params: TopologyParams,
        session: OperationSession,
    ): Flow<TopologyDiscoveryEvent> {
        val validation = TopologyParamsValidator.validate(params)
        if (!validation.isValid) {
            return flow {
                emit(TopologyDiscoveryEvent.Error(validation.errors))
            }
        }
        val normalizedTarget =
            HostValidator.normalize(params.targetIp)
                ?: return flow {
                    emit(
                        TopologyDiscoveryEvent.Error(
                            listOf(
                                ErrorInfo(
                                    ErrorCode.HOST_INVALID,
                                    args = listOf(params.targetIp),
                                    developerMessage = "Target IP or hostname must be valid",
                                ),
                            ),
                        ),
                    )
                }
        return repository.discover(params.copy(targetIp = normalizedTarget), session)
    }
}
