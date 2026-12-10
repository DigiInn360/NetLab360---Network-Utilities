package com.digiinn360.netlab.app.ui.screens.upnp

import com.digiinn360.netlab.app.platform.NetworkErrorKind
import com.digiinn360.netlab.app.platform.toNetworkErrorKind
import com.digiinn360.netlab.app.ui.components.ToolAnnouncementPhase
import com.digiinn360.netlab.core.domain.UpnpResults
import com.digiinn360.netlab.core.domain.UpnpScanSummary
import com.digiinn360.netlab.core.network.net.LocalNetworkBindingUnavailableException
import com.digiinn360.netlab.core.network.net.containsLocalNetworkPermissionDenied
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpLimits
import com.digiinn360.netlab.core.network.upnp.UpnpNoLocalNetworkException
import com.digiinn360.netlab.core.network.upnp.UpnpSocketIoException
import java.net.SocketException

/** Which screen state is showing; the screen animates between these. */
enum class UpnpScanPhase { IDLE, SCANNING, DONE, ERROR }

/** Why a scan failed; the screen maps each to plain-language text, never a raw socket message. */
enum class UpnpScanFailure { GENERAL, PERMISSION_DENIED, NO_LOCAL_NETWORK, NETWORK_FAILED }

data class UpnpUiState(
    val phase: UpnpScanPhase = UpnpScanPhase.IDLE,
    val devices: List<UpnpDevice> = emptyList(),
    val summary: UpnpScanSummary = UpnpScanSummary(),
    val elapsedMs: Long = 0L,
    val scanWindowMs: Long = UpnpLimits.DEFAULT_SCAN_WINDOW_MS,
    val failure: UpnpScanFailure? = null,
    val networkErrorKind: NetworkErrorKind = NetworkErrorKind.GENERAL,
    /** The device limit was reached; later responders were not listed. */
    val truncated: Boolean = false,
    /** The user stopped the scan before the window ended. */
    val stoppedEarly: Boolean = false,
    /** Results from the previous network were cleared because the network changed. */
    val clearedForNetworkChange: Boolean = false,
    /** Search text for the result list; kept across scans so a filter survives Scan again. */
    val searchQuery: String = "",
    /** Wall-clock time the last scan finished or was stopped, for "Scanned at". */
    val scannedAtMillis: Long? = null,
) {
    val isScanning: Boolean get() = phase == UpnpScanPhase.SCANNING

    /** Devices that match [searchQuery], in the same order the list shows them. */
    val visibleSummary: UpnpScanSummary
        get() =
            if (searchQuery.isBlank()) {
                summary
            } else {
                UpnpResults.summarize(filterUpnpDevices(devices, searchQuery), live = isScanning)
            }
}

/** Longest search text kept; longer input is cut, not rejected. */
internal const val UPNP_MAX_SEARCH_CHARS = 64

internal fun Throwable.toUpnpScanFailure(): UpnpScanFailure =
    when {
        containsLocalNetworkPermissionDenied() -> {
            UpnpScanFailure.PERMISSION_DENIED
        }

        this is UpnpNoLocalNetworkException -> {
            UpnpScanFailure.NO_LOCAL_NETWORK
        }

        this is UpnpSocketIoException || this is LocalNetworkBindingUnavailableException || this is SocketException -> {
            UpnpScanFailure.NETWORK_FAILED
        }

        else -> {
            UpnpScanFailure.GENERAL
        }
    }

/** A new scan starts from an empty list: SSDP results describe the network right now. */
internal fun startingUpnpScan(
    scanWindowMs: Long,
    searchQuery: String = "",
): UpnpUiState = UpnpUiState(phase = UpnpScanPhase.SCANNING, scanWindowMs = scanWindowMs, searchQuery = searchQuery)

/** While scanning, groups keep arrival order (see [UpnpResults.summarize]); the final sort comes at the end. */
internal fun UpnpUiState.withDevice(device: UpnpDevice): UpnpUiState {
    val merged = UpnpResults.merge(devices, device)
    return copy(devices = merged, summary = UpnpResults.summarize(merged, live = isScanning))
}

internal fun UpnpUiState.completed(
    truncated: Boolean,
    finishedAtMillis: Long? = null,
): UpnpUiState =
    copy(
        phase = UpnpScanPhase.DONE,
        truncated = truncated,
        elapsedMs = scanWindowMs,
        summary = UpnpResults.summarize(devices),
        scannedAtMillis = finishedAtMillis ?: scannedAtMillis,
    )

internal fun UpnpUiState.withSearchQuery(query: String): UpnpUiState = copy(searchQuery = query.take(UPNP_MAX_SEARCH_CHARS))

internal fun UpnpUiState.failed(error: Throwable): UpnpUiState =
    copy(
        phase = UpnpScanPhase.ERROR,
        failure = error.toUpnpScanFailure(),
        networkErrorKind = error.toNetworkErrorKind(),
    )

internal fun UpnpUiState.stoppedByUser(finishedAtMillis: Long? = null): UpnpUiState =
    if (isScanning) {
        copy(
            phase = UpnpScanPhase.DONE,
            stoppedEarly = true,
            summary = UpnpResults.summarize(devices),
            scannedAtMillis = finishedAtMillis ?: scannedAtMillis,
        )
    } else {
        this
    }

internal fun UpnpUiState.afterNetworkChange(): UpnpUiState = UpnpUiState(clearedForNetworkChange = devices.isNotEmpty(), searchQuery = searchQuery)

/** 0..1 progress through the listening window, for the scanning indicator. */
internal fun upnpScanProgress(
    elapsedMs: Long,
    scanWindowMs: Long,
): Float = if (scanWindowMs <= 0L) 0f else (elapsedMs.toFloat() / scanWindowMs).coerceIn(0f, 1f)

internal fun upnpAnnouncementPhase(uiState: UpnpUiState): ToolAnnouncementPhase? =
    when {
        uiState.phase == UpnpScanPhase.ERROR -> ToolAnnouncementPhase.ERROR
        uiState.isScanning -> ToolAnnouncementPhase.RUNNING
        uiState.phase == UpnpScanPhase.DONE && (uiState.stoppedEarly || uiState.truncated) -> ToolAnnouncementPhase.PARTIAL
        uiState.phase == UpnpScanPhase.DONE -> ToolAnnouncementPhase.FINISHED
        else -> null
    }
