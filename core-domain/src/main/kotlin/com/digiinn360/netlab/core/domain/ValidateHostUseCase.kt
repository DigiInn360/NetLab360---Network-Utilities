package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ErrorCode
import com.digiinn360.netlab.core.network.HostValidator
import com.digiinn360.netlab.core.network.NetworkResult

/**
 * Use case for validating a host string before issuing network commands.
 */
class ValidateHostUseCase : UseCase<String, NetworkResult<String>> {
    override suspend fun invoke(params: String): NetworkResult<String> =
        if (HostValidator.isValidHostname(params)) {
            NetworkResult.Success(params.trim())
        } else {
            NetworkResult.error(ErrorCode.HOST_INVALID, "Invalid host: '$params'", args = listOf(params))
        }
}
