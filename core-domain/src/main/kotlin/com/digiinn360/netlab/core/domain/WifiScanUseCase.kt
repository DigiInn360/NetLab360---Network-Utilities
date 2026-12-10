package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.operation.OperationSession
import com.digiinn360.netlab.core.network.wifi.WifiScanRepository
import com.digiinn360.netlab.core.network.wifi.WifiScanResult

/**
 * Use case that orchestrates a Wi-Fi environment scan.
 *
 * The use case is a thin delegation layer – it validates preconditions and
 * delegates to the [WifiScanRepository] for the actual platform work.
 */
class WifiScanUseCase(
    private val repository: WifiScanRepository,
) {
    /** True when the device has Wi-Fi hardware. */
    val isSupported: Boolean get() = repository.isSupported

    /**
     * Trigger (or read cached) scan results.
     *
     * @throws WifiNotSupportedException if the device lacks Wi-Fi hardware.
     * @throws Exception propagated from the repository on I/O or permission errors.
     */
    suspend operator fun invoke(trigger: Boolean = true): WifiScanResult {
        if (!repository.isSupported) throw WifiNotSupportedException()
        return repository.scan(trigger)
    }

    /** Executes this scan within the caller's bounded operation session. */
    suspend operator fun invoke(
        trigger: Boolean = true,
        operationSession: OperationSession,
    ): WifiScanResult {
        if (!repository.isSupported) throw WifiNotSupportedException()
        return repository.scan(trigger, operationSession)
    }
}

class WifiNotSupportedException : Exception("Wi-Fi hardware not available on this device")
