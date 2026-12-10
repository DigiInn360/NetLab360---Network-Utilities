package com.digiinn360.netlab.app.ui.screens.upnp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.platform.NetworkStatusProvider
import com.digiinn360.netlab.app.platform.NoOpNetworkStatusProvider
import com.digiinn360.netlab.core.domain.UpnpScanUseCase
import com.digiinn360.netlab.core.network.SystemMonotonicClock
import com.digiinn360.netlab.core.network.elapsedMillisSince
import com.digiinn360.netlab.core.network.upnp.UpnpLimits
import com.digiinn360.netlab.core.network.upnp.UpnpUpdate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UpnpViewModel
    @Inject
    constructor(
        private val useCase: UpnpScanUseCase,
        networkStatusProvider: NetworkStatusProvider = NoOpNetworkStatusProvider,
    ) : ViewModel() {
        val networkStatus: StateFlow<NetworkStatus> = networkStatusProvider.status

        private val _uiState = MutableStateFlow(UpnpUiState())
        val uiState: StateFlow<UpnpUiState> = _uiState.asStateFlow()

        /** Wall clock for "Scanned at"; a seam for tests, not injected. */
        internal var wallClock: () -> Long = System::currentTimeMillis

        private var scanJob: Job? = null
        private var timerJob: Job? = null

        /** Bumped for every scan, Stop and network change, so a finished scan never writes over a newer one. */
        private var generation = 0L

        init {
            // The first value is the network already in use, so it is not a change.
            viewModelScope.launch {
                networkStatus
                    .map { it.networkId }
                    .distinctUntilChanged()
                    .drop(1)
                    .collect { onNetworkChanged() }
            }
        }

        fun startScan(scanWindowMs: Long = UpnpLimits.DEFAULT_SCAN_WINDOW_MS) {
            if (_uiState.value.isScanning) return
            val scan = ++generation
            _uiState.value = startingUpnpScan(scanWindowMs, _uiState.value.searchQuery)
            startTimer(scan)
            scanJob = viewModelScope.launch { collectScan(scan, scanWindowMs) }
        }

        /** Stops listening; devices heard so far stay listed. */
        fun stopScan() {
            if (!_uiState.value.isScanning) return
            generation++
            cancelJobs()
            _uiState.update { it.stoppedByUser(wallClock()) }
        }

        /** Filters the listed devices; Copy and Share follow the same filter. */
        fun onSearchChange(query: String) {
            _uiState.update { it.withSearchQuery(query) }
        }

        /** Same as starting again; named for the error card's Retry and the empty state's Scan again. */
        fun retry() = startScan(_uiState.value.scanWindowMs)

        @Suppress("TooGenericExceptionCaught") // Every failure becomes a typed, plain-language error state.
        private suspend fun collectScan(
            scan: Long,
            scanWindowMs: Long,
        ) {
            try {
                useCase(scanWindowMs).collect { update -> if (scan == generation) onUpdate(update) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (scan == generation) _uiState.update { it.failed(failure) }
            } finally {
                if (scan == generation) {
                    timerJob?.cancel()
                    // A flow that ends without ScanComplete still leaves the scanning state.
                    _uiState.update { if (it.isScanning) it.completed(truncated = false, wallClock()) else it }
                }
            }
        }

        private fun onUpdate(update: UpnpUpdate) {
            when (update) {
                is UpnpUpdate.DeviceUpdated -> {
                    _uiState.update { it.withDevice(update.device) }
                }

                is UpnpUpdate.ScanComplete -> {
                    timerJob?.cancel()
                    _uiState.update { it.completed(update.truncated, wallClock()) }
                }
            }
        }

        private fun startTimer(scan: Long) {
            timerJob?.cancel()
            val started = SystemMonotonicClock.nowNanos()
            timerJob =
                viewModelScope.launch {
                    while (scan == generation && _uiState.value.isScanning) {
                        delay(ELAPSED_TICK_MS)
                        val elapsed = SystemMonotonicClock.elapsedMillisSince(started)
                        _uiState.update { current ->
                            if (scan == generation && current.isScanning) current.copy(elapsedMs = elapsed) else current
                        }
                    }
                }
        }

        private fun onNetworkChanged() {
            generation++
            cancelJobs()
            _uiState.update { it.afterNetworkChange() }
        }

        private fun cancelJobs() {
            scanJob?.cancel()
            scanJob = null
            timerJob?.cancel()
            timerJob = null
        }

        override fun onCleared() {
            cancelJobs()
        }

        companion object {
            /** The screen shows a progress bar and whole seconds, so a quarter-second tick is plenty. */
            const val ELAPSED_TICK_MS = 250L
        }
    }
