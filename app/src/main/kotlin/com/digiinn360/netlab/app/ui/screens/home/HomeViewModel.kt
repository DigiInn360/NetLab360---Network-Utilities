package com.digiinn360.netlab.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.platform.LinkInfo
import com.digiinn360.netlab.app.platform.LinkInfoProvider
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.platform.NetworkStatusProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Feeds the Home "Your network" card. It re-reads the link whenever connectivity changes and when
 * the screen asks (on resume), so the addresses shown are the ones the tools would start from.
 */
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val linkInfoProvider: LinkInfoProvider,
        networkStatusProvider: NetworkStatusProvider,
    ) : ViewModel() {
        private val refreshRequests = MutableStateFlow(0)

        val network: StateFlow<HomeNetworkState> =
            combine(networkStatusProvider.status, refreshRequests) { status, _ -> status }
                .map<NetworkStatus, HomeNetworkState> { status ->
                    HomeNetworkState.Ready(homeNetworkSummary(status, readLink()))
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeNetworkState.Loading)

        /** Reads the link again, for changes the connectivity callbacks do not report (for example on resume). */
        fun refresh() {
            refreshRequests.update { it + 1 }
        }

        private suspend fun readLink(): LinkInfo? = withContext(Dispatchers.IO) { runCatching { linkInfoProvider.getLinkInfo() }.getOrNull() }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
