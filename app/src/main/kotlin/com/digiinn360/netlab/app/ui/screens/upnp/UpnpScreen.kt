@file:Suppress("FunctionNaming")

package com.digiinn360.netlab.app.ui.screens.upnp

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.platform.NetworkErrorKind
import com.digiinn360.netlab.app.platform.NetworkStatus
import com.digiinn360.netlab.app.ui.components.HelpSection
import com.digiinn360.netlab.app.ui.components.NetworkStatusBanner
import com.digiinn360.netlab.app.ui.components.NetworkStatusScope
import com.digiinn360.netlab.app.ui.components.ToolHelpSheet
import com.digiinn360.netlab.app.ui.components.ToolHeroHeader
import com.digiinn360.netlab.app.ui.components.ToolStateAnnouncer
import com.digiinn360.netlab.app.ui.components.ToolStopButton
import com.digiinn360.netlab.app.ui.components.ToolTouchTargetSize
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.components.rememberLocalNetworkPermissionRequester
import com.digiinn360.netlab.app.ui.components.rememberReducedMotion
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.AppShapes
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.util.shareText
import com.digiinn360.netlab.core.domain.UpnpScanSummary
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpLimits

/** Entrance slide distance as a fraction of the content height (1/SLIDE_DIVISOR). */
private const val ENTER_SLIDE_DIVISOR = 12
private const val MILLIS_PER_SECOND = 1_000L

/** The status panel above the results; the screen cross-fades between these. */
internal enum class UpnpPanel { IDLE, SCANNING, RESULTS, EMPTY, ERROR }

internal fun panelFor(state: UpnpUiState): UpnpPanel =
    when (state.phase) {
        UpnpScanPhase.IDLE -> UpnpPanel.IDLE
        UpnpScanPhase.SCANNING -> UpnpPanel.SCANNING
        UpnpScanPhase.ERROR -> UpnpPanel.ERROR
        UpnpScanPhase.DONE -> if (state.devices.isEmpty()) UpnpPanel.EMPTY else UpnpPanel.RESULTS
    }

/** UPnP Scanner: SSDP discovery of UPnP/DLNA devices, grouped by kind, with a router port-mapping check. */
@Composable
fun UpnpScreen(viewModel: UpnpViewModel = hiltViewModel()) {
    val requestLocalNetworkPermission = rememberLocalNetworkPermissionRequester()
    LaunchedEffect(Unit) { requestLocalNetworkPermission() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val announcementPhase = upnpAnnouncementPhase(uiState = state)
    ToolStateAnnouncer(stringResource(R.string.upnp_title), announcementPhase)

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val uriHandler = LocalUriHandler.current
    val reducedMotion = rememberReducedMotion()

    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize(),
        enter =
            if (reducedMotion) {
                fadeIn(AppMotion.enter())
            } else {
                fadeIn(AppMotion.enter()) + slideInVertically(AppMotion.enter()) { it / ENTER_SLIDE_DIVISOR }
            },
    ) {
        UpnpContent(
            state = state,
            networkStatus = networkStatus,
            expanded = expanded,
            actions =
                UpnpActions(
                    onScan = { viewModel.startScan() },
                    onStop = viewModel::stopScan,
                    onRetry = viewModel::retry,
                    onHelp = { showHelp = true },
                    onGrantPermission = requestLocalNetworkPermission,
                    onOpenWebPage = { url -> runCatching { uriHandler.openUri(url) } },
                    onSearchChange = viewModel::onSearchChange,
                ),
        )
    }

    if (showHelp) UpnpHelpSheet(onDismiss = { showHelp = false })
}

/** Every callback the content needs, grouped so composables keep short parameter lists. */
internal class UpnpActions(
    val onScan: () -> Unit,
    val onStop: () -> Unit,
    val onRetry: () -> Unit,
    val onHelp: () -> Unit,
    val onGrantPermission: () -> Unit,
    val onOpenWebPage: (String) -> Unit,
    val onSearchChange: (String) -> Unit,
)

/** What the result list shows after the search filter, plus the Copy/Share text for exactly that. */
internal class UpnpVisibleResults(
    val summary: UpnpScanSummary,
    val devices: List<UpnpDevice>,
    val scannedAt: String?,
    val report: String,
    val shareLabels: UpnpShareLabels,
)

@Composable
private fun rememberVisibleResults(state: UpnpUiState): UpnpVisibleResults {
    val resources = LocalContext.current.resources
    val shareLabels = remember(resources) { upnpShareLabels(resources) }
    val summary =
        remember(state.summary, state.devices, state.searchQuery, state.isScanning) { state.visibleSummary }
    val devices = remember(summary) { summary.groups.flatMap { it.devices } }
    val scannedAt = remember(state.scannedAtMillis) { state.scannedAtMillis?.let { UpnpFormatting.clockTime(it) } }
    // Copy and Share export exactly what the list shows, so the filter is part of the report.
    val report =
        remember(devices, state.isScanning, state.stoppedEarly, scannedAt, state.searchQuery, shareLabels) {
            buildUpnpShareText(
                devices = devices,
                labels = shareLabels,
                isScanning = state.isScanning,
                stoppedEarly = state.stoppedEarly,
                scannedAt = scannedAt,
                filterQuery = state.searchQuery,
            )
        }
    return UpnpVisibleResults(summary, devices, scannedAt, report, shareLabels)
}

@Composable
private fun UpnpContent(
    state: UpnpUiState,
    networkStatus: NetworkStatus,
    expanded: SnapshotStateMap<String, Boolean>,
    actions: UpnpActions,
) {
    val visible = rememberVisibleResults(state)
    val context = LocalContext.current
    val shareSubject = stringResource(R.string.upnp_share_subject)
    val onShare = { context.shareText(visible.report, shareSubject) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppSpacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.cardGap),
    ) {
        item(key = "hero") {
            ToolHeroHeader(
                title = stringResource(R.string.upnp_title),
                subtitle = stringResource(R.string.upnp_subtitle),
                icon = Icons.Default.Cast,
                onHelpClick = actions.onHelp,
            )
        }
        item(key = "network") {
            NetworkStatusBanner(
                status = networkStatus,
                scope = NetworkStatusScope.LOCAL_NETWORK,
                permissionDenied = state.networkErrorKind == NetworkErrorKind.LOCAL_NETWORK_PERMISSION_DENIED,
                onGrantPermission = actions.onGrantPermission,
            )
        }
        if (state.clearedForNetworkChange) {
            item(key = "network-changed") { NoteRow(stringResource(R.string.upnp_network_changed_note)) }
        }
        item(key = "controls") {
            UpnpControls(state.isScanning, hasResults = state.devices.isNotEmpty(), actions.onScan, actions.onStop)
        }
        item(key = "panel") { UpnpStatePanel(state, visible, actions.onRetry, onShare) }
        if (state.devices.isNotEmpty()) {
            item(key = "search") { UpnpSearchField(state.searchQuery, actions.onSearchChange) }
        }
        if (state.searchQuery.isNotBlank() && state.devices.isNotEmpty() && visible.devices.isEmpty()) {
            item(key = "no-match") { UpnpNoMatchCard(state.searchQuery, onClear = { actions.onSearchChange("") }) }
        }
        upnpResultItems(state, visible, expanded, actions.onOpenWebPage)
    }
}

/** Scan / Stop. Repeated actions do not animate their trigger (DESIGN.md), so this simply swaps. */
@Composable
private fun UpnpControls(
    isScanning: Boolean,
    hasResults: Boolean,
    onScan: () -> Unit,
    onStop: () -> Unit,
) {
    val buttonModifier = Modifier.fillMaxWidth().heightIn(min = ToolTouchTargetSize)
    if (isScanning) {
        ToolStopButton(text = stringResource(R.string.upnp_stop_button), onClick = onStop, modifier = buttonModifier)
    } else {
        Button(onClick = hapticAction(onScan), modifier = buttonModifier, shape = AppShapes.pill) {
            Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(AppSpacing.s))
            Text(stringResource(if (hasResults) R.string.upnp_scan_again else R.string.upnp_scan_button))
        }
    }
}

@Composable
private fun UpnpStatePanel(
    state: UpnpUiState,
    visible: UpnpVisibleResults,
    onRetry: () -> Unit,
    onShare: () -> Unit,
) {
    AnimatedContent(
        targetState = panelFor(state),
        transitionSpec = { fadeIn(AppMotion.enter()) togetherWith fadeOut(AppMotion.exit()) },
        label = "upnp-panel",
        modifier = Modifier.fillMaxWidth(),
    ) { panel ->
        when (panel) {
            UpnpPanel.IDLE -> UpnpIdlePanel()
            UpnpPanel.SCANNING -> UpnpScanningPanel(state)
            UpnpPanel.RESULTS -> UpnpResultsHeader(state, visible, onShare)
            UpnpPanel.EMPTY -> UpnpEmptyPanel(onScanAgain = onRetry)
            UpnpPanel.ERROR -> UpnpErrorPanel(state.failure, onRetry)
        }
    }
}

/**
 * Port-mapping warning first (always, whatever the filter: it is about the network, not one row),
 * then one header and card list per category for the devices the filter keeps.
 */
private fun LazyListScope.upnpResultItems(
    state: UpnpUiState,
    visible: UpnpVisibleResults,
    expanded: SnapshotStateMap<String, Boolean>,
    onOpenWebPage: (String) -> Unit,
) {
    val routers = state.summary.portMappingRouters
    if (routers.isNotEmpty()) {
        item(key = "port-mapping") { UpnpPortMappingCard(routers, onOpenWebPage, Modifier.animateItem()) }
    }
    visible.summary.groups.forEach { group ->
        item(key = "group-${group.category.name}") {
            UpnpCategoryHeader(group.category, group.devices.size, Modifier.animateItem())
        }
        items(group.devices, key = { "device-${it.id}" }) { device ->
            UpnpDeviceCard(
                device = device,
                labels = visible.shareLabels,
                scanning = state.isScanning,
                expanded = expanded[device.id] == true,
                onToggle = { expanded[device.id] = expanded[device.id] != true },
                onOpenWebPage = onOpenWebPage,
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun UpnpHelpSheet(onDismiss: () -> Unit) {
    ToolHelpSheet(
        title = stringResource(R.string.upnp_help_title),
        conceptHeading = stringResource(R.string.upnp_help_concept_heading),
        conceptBody = stringResource(R.string.upnp_help_concept_body),
        sections =
            listOf(
                HelpSection(
                    heading = stringResource(R.string.upnp_help_what_heading),
                    body =
                        stringResource(
                            R.string.upnp_help_what_body,
                            (UpnpLimits.DEFAULT_SCAN_WINDOW_MS / MILLIS_PER_SECOND).toInt(),
                        ),
                ),
                HelpSection(
                    heading = stringResource(R.string.upnp_help_results_heading),
                    body = "",
                    bullets = stringArrayResource(R.array.upnp_help_results_bullets).toList(),
                ),
            ),
        onDismiss = onDismiss,
    )
}
