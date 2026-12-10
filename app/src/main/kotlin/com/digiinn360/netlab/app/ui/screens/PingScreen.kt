package com.digiinn360.netlab.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.DisabledActionHint
import com.digiinn360.netlab.app.ui.components.HelpSection
import com.digiinn360.netlab.app.ui.components.HostNextStepsRow
import com.digiinn360.netlab.app.ui.components.NetworkStatusBanner
import com.digiinn360.netlab.app.ui.components.NetworkStatusScope
import com.digiinn360.netlab.app.ui.components.NextStep
import com.digiinn360.netlab.app.ui.components.RecentHostsRow
import com.digiinn360.netlab.app.ui.components.ResultActionsRow
import com.digiinn360.netlab.app.ui.components.ToolAnnouncementPhase
import com.digiinn360.netlab.app.ui.components.ToolErrorCard
import com.digiinn360.netlab.app.ui.components.ToolHelpSheet
import com.digiinn360.netlab.app.ui.components.ToolHeroHeader
import com.digiinn360.netlab.app.ui.components.ToolRetryButton
import com.digiinn360.netlab.app.ui.components.ToolStateAnnouncer
import com.digiinn360.netlab.app.ui.components.ToolStopButton
import com.digiinn360.netlab.app.ui.components.ToolTextField
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.components.messageRes
import com.digiinn360.netlab.app.ui.components.rememberCopyWithFeedback
import com.digiinn360.netlab.app.ui.components.rememberDismissKeyboard
import com.digiinn360.netlab.app.ui.components.rememberLocalNetworkPermissionRequester
import com.digiinn360.netlab.app.ui.components.scrollEdgeFade
import com.digiinn360.netlab.app.ui.components.sliderColorsFor
import com.digiinn360.netlab.app.ui.i18n.asString
import com.digiinn360.netlab.app.ui.navigation.ToolSource
import com.digiinn360.netlab.app.ui.screens.ping.PING_ROLLING_WINDOW
import com.digiinn360.netlab.app.ui.screens.ping.PingCsvSerializer
import com.digiinn360.netlab.app.ui.screens.ping.PingHttpStatusBadge
import com.digiinn360.netlab.app.ui.screens.ping.PingMethodSelector
import com.digiinn360.netlab.app.ui.screens.ping.PingPortField
import com.digiinn360.netlab.app.ui.screens.ping.PingSuggestion
import com.digiinn360.netlab.app.ui.screens.ping.PingUiState
import com.digiinn360.netlab.app.ui.screens.ping.PingVerdict
import com.digiinn360.netlab.app.ui.screens.ping.PingVerdictLevel
import com.digiinn360.netlab.app.ui.screens.ping.PingViewModel
import com.digiinn360.netlab.app.ui.screens.ping.engineLabelRes
import com.digiinn360.netlab.app.ui.screens.ping.labelRes
import com.digiinn360.netlab.app.ui.screens.ping.pingAxisLabel
import com.digiinn360.netlab.app.ui.screens.ping.pingBarFraction
import com.digiinn360.netlab.app.ui.screens.ping.pingChartSuccessSegments
import com.digiinn360.netlab.app.ui.screens.ping.pingHttpMethodOf
import com.digiinn360.netlab.app.ui.screens.ping.pingHttpStatusMix
import com.digiinn360.netlab.app.ui.screens.ping.pingLossLabel
import com.digiinn360.netlab.app.ui.screens.ping.pingMethod
import com.digiinn360.netlab.app.ui.screens.ping.pingMethodChanged
import com.digiinn360.netlab.app.ui.screens.ping.pingMethodChipText
import com.digiinn360.netlab.app.ui.screens.ping.pingMethodTargetText
import com.digiinn360.netlab.app.ui.screens.ping.pingPortOrNull
import com.digiinn360.netlab.app.ui.screens.ping.pingRowRtt
import com.digiinn360.netlab.app.ui.screens.ping.pingStartHintVisible
import com.digiinn360.netlab.app.ui.screens.ping.pingStartTarget
import com.digiinn360.netlab.app.ui.screens.ping.pingSuggestion
import com.digiinn360.netlab.app.ui.screens.ping.pingTargetHost
import com.digiinn360.netlab.app.ui.screens.ping.pingTimeoutLabel
import com.digiinn360.netlab.app.ui.screens.ping.pingTimeoutOptions
import com.digiinn360.netlab.app.ui.screens.ping.pingVerdict
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.MonoFamily
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.app.util.shareCsvFile
import com.digiinn360.netlab.app.util.shareText
import com.digiinn360.netlab.core.network.HostValidator
import com.digiinn360.netlab.core.network.ping.PingHttpTarget
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingStats
import com.digiinn360.netlab.core.network.ping.PingStatus

object PingScreenTestTags {
    const val VERDICT = "ping_verdict"
    const val CONTENT_LIST = "ping_content_list"
    const val COUNT_SLIDER = "ping_count_slider"
    const val HOST_FIELD = "ping_host_field"
    const val SOURCE_CONTEXT = "ping_source_context"
    const val CLEAR_PREFILL_ACTION = "ping_clear_prefill_action"
    const val INVALID_HANDOFF = "ping_invalid_handoff"
    const val INTERRUPTED_BANNER = "ping_interrupted_banner"
    const val STALE_RESULT = "ping_stale_result"
    const val STALE_METHOD = "ping_stale_method"
    const val METHOD_CHIP = "ping_method_chip"
    const val STATUS_MIX = "ping_status_mix"
    const val SUGGESTION = "ping_suggestion"

    /** Index of the idle/running/finished/error results panel within [CONTENT_LIST]. */
    const val RESULTS_PANEL_INDEX = 2
}

@Composable
fun PingScreen(viewModel: PingViewModel = hiltViewModel()) {
    val requestLocalNetworkPermission = rememberLocalNetworkPermissionRequester(viewModel::startPing)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val announcementPhase =
        when (uiState) {
            is PingUiState.Idle -> null

            is PingUiState.Running -> ToolAnnouncementPhase.RUNNING

            // Packet loss is a measured result, not an incomplete operation.
            is PingUiState.Finished -> ToolAnnouncementPhase.FINISHED

            is PingUiState.Error -> ToolAnnouncementPhase.ERROR
        }
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val host by viewModel.host.collectAsStateWithLifecycle()
    val count by viewModel.count.collectAsStateWithLifecycle()
    val timeoutMs by viewModel.timeoutMs.collectAsStateWithLifecycle()
    val payloadBytes by viewModel.payloadBytes.collectAsStateWithLifecycle()
    val ttl by viewModel.ttl.collectAsStateWithLifecycle()
    val intervalMs by viewModel.intervalMs.collectAsStateWithLifecycle()
    val continuousMode by viewModel.continuousMode.collectAsStateWithLifecycle()
    val method by viewModel.method.collectAsStateWithLifecycle()
    val portText by viewModel.portText.collectAsStateWithLifecycle()
    val recentHosts by viewModel.recentHosts.collectAsStateWithLifecycle()
    val hasInvalidHandoff by viewModel.hasInvalidHandoff.collectAsStateWithLifecycle()
    val sourceContext by viewModel.sourceContextState.collectAsStateWithLifecycle()
    val gateway by viewModel.gateway.collectAsStateWithLifecycle()
    val sourceLabel =
        when (sourceContext) {
            com.digiinn360.netlab.app.ui.navigation.ToolSource.LAN -> R.string.ping_source_lan
            com.digiinn360.netlab.app.ui.navigation.ToolSource.MDNS -> R.string.ping_source_mdns
            else -> null
        }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep screen on during a continuous ping session.
    val isRunningContinuous = uiState is PingUiState.Running && (uiState as PingUiState.Running).isContinuous
    DisposableEffect(isRunningContinuous) {
        val window = (context as? Activity)?.window
        if (isRunningContinuous) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Stop the run when the activity is backgrounded or the screen is locked (ON_STOP).
    // Rotation also reaches ON_STOP; the Activity reports it via isChangingConfigurations,
    // and the run must survive that.
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    val changingConfigurations = (context as? Activity)?.isChangingConfigurations == true
                    viewModel.onLifecycleStop(configurationChange = changingConfigurations)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val screenAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = AppMotion.enter(400),
        label = "screen-alpha",
    )
    var showHelp by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().alpha(screenAlpha).testTag(PingScreenTestTags.CONTENT_LIST),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box {
                ToolStateAnnouncer(stringResource(R.string.help_ping_title), announcementPhase)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PingHeroHeader(onHelpClick = { showHelp = true })
                    NetworkStatusBanner(networkStatus, scope = NetworkStatusScope.INTERNET)
                }
            }
        }

        if (hasInvalidHandoff) {
            item {
                Text(
                    text = stringResource(R.string.ping_invalid_handoff),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(PingScreenTestTags.INVALID_HANDOFF),
                )
            }
        }

        if (sourceLabel != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(sourceLabel),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.testTag(PingScreenTestTags.SOURCE_CONTEXT),
                    )
                    TextButton(
                        onClick = viewModel::clearPrefill,
                        enabled = uiState !is PingUiState.Running,
                        modifier = Modifier.testTag(PingScreenTestTags.CLEAR_PREFILL_ACTION),
                    ) {
                        Text(stringResource(R.string.clear))
                    }
                }
            }
        }

        item {
            PingInputCard(
                host = host,
                count = count,
                timeoutMs = timeoutMs,
                payloadBytes = payloadBytes,
                ttl = ttl,
                intervalMs = intervalMs,
                isRunning = uiState is PingUiState.Running,
                continuousMode = continuousMode,
                method = method,
                portText = portText,
                recentHosts = recentHosts,
                onHostChange = viewModel::onHostChange,
                onMethodChange = viewModel::onMethodChange,
                onPortChange = viewModel::onPortChange,
                onCountChange = viewModel::onCountChange,
                onTimeoutChange = viewModel::onTimeoutChange,
                onPayloadSizeChange = viewModel::onPayloadSizeChange,
                onTtlChange = viewModel::onTtlChange,
                onIntervalChange = viewModel::onIntervalChange,
                onResetAdvanced = viewModel::onResetAdvancedOptions,
                onToggleContinuous = viewModel::onToggleContinuous,
                onStart = { requestLocalNetworkPermission(pingStartTarget(host, method) ?: host) },
                onStop = viewModel::onStop,
                onRemoveRecentHost = viewModel::removeRecentHost,
                onClearRecentHosts = viewModel::clearRecentHosts,
            )
        }

        item {
            AnimatedContent(
                targetState = uiState,
                transitionSpec = {
                    (fadeIn(AppMotion.enter(300)) + slideInVertically(AppMotion.enter(300)) { it / 8 })
                        .togetherWith(fadeOut(AppMotion.exit(200)))
                },
                contentKey = { it::class },
                label = "ping_state",
            ) { state ->
                when (state) {
                    is PingUiState.Idle -> {
                        PingIdlePanel(
                            hasHost = host.isNotBlank(),
                            gateway = gateway,
                            onQuickTarget = { target ->
                                viewModel.onHostChange(target)
                                requestLocalNetworkPermission(target)
                            },
                        )
                    }

                    is PingUiState.Running -> {
                        PingRunningPanel(state)
                    }

                    is PingUiState.Finished -> {
                        PingFinishedPanel(
                            state = state,
                            currentHost = pingStartTarget(host, method) ?: host.trim(),
                            currentMethod = method,
                            currentPortText = portText,
                            onToggleRaw = viewModel::onToggleRawView,
                            onClear = viewModel::onClearResults,
                            onTrySuggestion = { suggestion ->
                                viewModel.onApplySuggestion(suggestion)
                                requestLocalNetworkPermission(
                                    pingStartTarget(suggestion.hostText, suggestion.method) ?: suggestion.hostText,
                                )
                            },
                        )
                    }

                    is PingUiState.Error -> {
                        PingErrorPanel(
                            message = state.text.asString(),
                            onRetry = { requestLocalNetworkPermission(pingStartTarget(host, method) ?: host) },
                            onClear = viewModel::onClearResults,
                        )
                    }
                }
            }
        }
    }

    if (showHelp) {
        ToolHelpSheet(
            title = stringResource(R.string.help_ping_title),
            conceptHeading = stringResource(R.string.help_ping_concept_heading),
            conceptBody = stringResource(R.string.help_ping_concept_body),
            sections =
                listOf(
                    HelpSection(stringResource(R.string.help_ping_what_heading), stringResource(R.string.help_ping_what_body)),
                    HelpSection(
                        heading = stringResource(R.string.help_ping_params_heading),
                        body = "",
                        bullets = stringArrayResource(R.array.help_ping_params_bullets).toList(),
                    ),
                    HelpSection(
                        heading = stringResource(R.string.help_ping_results_heading),
                        body = "",
                        bullets = stringArrayResource(R.array.help_ping_results_bullets).toList(),
                    ),
                ),
            onDismiss = { showHelp = false },
        )
    }
}

@Composable
private fun PingHeroHeader(onHelpClick: () -> Unit) {
    ToolHeroHeader(
        title = stringResource(R.string.ping_screen_title),
        subtitle = stringResource(R.string.ping_screen_subtitle),
        icon = Icons.Default.NetworkCheck,
        onHelpClick = onHelpClick,
        iconContent = {
            Box(
                modifier =
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.tertiary,
                                ),
                            ),
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.NetworkCheck,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    )
}

@Composable
private fun PingInputCard(
    host: String,
    count: Int,
    timeoutMs: Int,
    payloadBytes: Int,
    ttl: Int,
    intervalMs: Int,
    isRunning: Boolean,
    continuousMode: Boolean,
    method: PingMethod,
    portText: String,
    recentHosts: List<String>,
    onHostChange: (String) -> Unit,
    onMethodChange: (PingMethod) -> Unit,
    onPortChange: (String) -> Unit,
    onCountChange: (Int) -> Unit,
    onTimeoutChange: (Int) -> Unit,
    onPayloadSizeChange: (Int) -> Unit,
    onTtlChange: (Int) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onResetAdvanced: () -> Unit,
    onToggleContinuous: (Boolean) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRemoveRecentHost: (String) -> Unit,
    onClearRecentHosts: () -> Unit,
) {
    val dismissKeyboard = rememberDismissKeyboard()
    // For TCP a typed "host:port" is valid: the port is split off when the run starts.
    val normalizedHost = pingStartTarget(host, method)
    val isHostInvalid = host.isNotBlank() && normalizedHost == null
    val hostCarriesPort = method == PingMethod.TCP && pingTargetHost(host, method) == null && normalizedHost != null
    val portReady = method != PingMethod.TCP || hostCarriesPort || pingPortOrNull(portText) != null
    val canStart = normalizedHost != null && portReady
    val isHttp = method == PingMethod.HTTP
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PingMethodSelector(
                method = method,
                enabled = !isRunning,
                onMethodChange = onMethodChange,
            )

            // Host input (HTTP also accepts a URL)
            ToolTextField(
                value = host,
                onValueChange = onHostChange,
                label = {
                    Text(stringResource(if (isHttp) R.string.ping_method_http_host_label else R.string.ping_host_label))
                },
                placeholder = {
                    Text(
                        stringResource(
                            if (isHttp) R.string.ping_method_http_host_placeholder else R.string.ping_host_placeholder,
                        ),
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null)
                },
                isError = isHostInvalid,
                supportingText =
                    if (isHostInvalid) {
                        {
                            Text(
                                stringResource(
                                    if (isHttp && PingHttpTarget.looksLikeUrl(host)) {
                                        R.string.ping_method_http_url_invalid
                                    } else {
                                        HostValidator.problemOf(host)?.messageRes() ?: R.string.error_host_invalid
                                    },
                                ),
                            )
                        }
                    } else if (isHttp && !PingHttpTarget.looksLikeUrl(host)) {
                        { Text(stringResource(R.string.ping_method_http_default_scheme)) }
                    } else {
                        null
                    },
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                keyboardActions =
                    KeyboardActions(onGo = {
                        dismissKeyboard()
                        if (!isRunning && canStart) onStart()
                    }),
                modifier = Modifier.fillMaxWidth().testTag(PingScreenTestTags.HOST_FIELD),
                enabled = !isRunning,
            )

            PingPortField(
                visible = method == PingMethod.TCP,
                portText = portText,
                enabled = !isRunning,
                onPortChange = onPortChange,
                onDone = {
                    dismissKeyboard()
                    if (!isRunning && canStart) onStart()
                },
            )

            RecentHostsRow(
                recentHosts = recentHosts,
                onHostSelected = onHostChange,
                onRemoveHost = onRemoveRecentHost,
                onClearAll = onClearRecentHosts,
            )

            // Continuous mode toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AllInclusive,
                        contentDescription = null,
                        tint =
                            if (continuousMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ping_continuous_label),
                        style = MaterialTheme.typography.labelMedium,
                        color =
                            if (continuousMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
                Switch(
                    checked = continuousMode,
                    onCheckedChange = { if (!isRunning) onToggleContinuous(it) },
                    enabled = !isRunning,
                )
            }

            // Count slider — hidden in continuous mode
            if (!continuousMode) {
                PingSliderRow(
                    label = "${stringResource(R.string.ping_count_label)}: $count",
                    value = count.toFloat(),
                    valueRange = 1f..100f,
                    steps = 98,
                    onValueChange = { onCountChange(it.toInt()) },
                    enabled = !isRunning,
                    sliderTestTag = PingScreenTestTags.COUNT_SLIDER,
                )
            }

            // Timeout chips
            PingTimeoutRow(
                timeoutMs = timeoutMs,
                onTimeoutChange = onTimeoutChange,
                enabled = !isRunning,
            )

            if (method != PingMethod.ICMP) {
                Text(
                    text = stringResource(R.string.ping_method_icmp_only_options),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PingAdvancedOptions(
                payloadBytes = payloadBytes,
                ttl = ttl,
                intervalMs = intervalMs,
                onPayloadSizeChange = onPayloadSizeChange,
                onTtlChange = onTtlChange,
                onIntervalChange = onIntervalChange,
                onResetAdvanced = onResetAdvanced,
                enabled = !isRunning,
            )

            // Action button
            if (isRunning) {
                ToolStopButton(
                    text = stringResource(R.string.ping_stop_button),
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Button(
                    onClick =
                        hapticAction {
                            dismissKeyboard()
                            onStart()
                        },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = canStart && !isRunning,
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ping_start_button))
                }
                if (pingStartHintVisible(host)) {
                    // A disabled button needs its reason next to it (PHA-12, V6A-12).
                    DisabledActionHint(stringResource(R.string.ping_start_disabled_hint))
                }
            }
        }
    }
}

@Composable
private fun PingAdvancedOptions(
    payloadBytes: Int,
    ttl: Int,
    intervalMs: Int,
    onPayloadSizeChange: (Int) -> Unit,
    onTtlChange: (Int) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onResetAdvanced: () -> Unit,
    enabled: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.ping_advanced_options),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = { expanded = !expanded }, enabled = enabled) {
                    Text(
                        if (expanded) {
                            stringResource(R.string.action_collapse)
                        } else {
                            stringResource(R.string.action_expand)
                        },
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                PingAdvancedSliders(
                    payloadBytes = payloadBytes,
                    ttl = ttl,
                    intervalMs = intervalMs,
                    onPayloadSizeChange = onPayloadSizeChange,
                    onTtlChange = onTtlChange,
                    onIntervalChange = onIntervalChange,
                    onResetAdvanced = onResetAdvanced,
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun PingAdvancedSliders(
    payloadBytes: Int,
    ttl: Int,
    intervalMs: Int,
    onPayloadSizeChange: (Int) -> Unit,
    onTtlChange: (Int) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onResetAdvanced: () -> Unit,
    enabled: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PingSliderRow(
            label = stringResource(R.string.ping_payload_label, payloadBytes),
            value = payloadBytes.toFloat(),
            valueRange = 0f..1472f,
            steps = 31,
            onValueChange = { onPayloadSizeChange(it.toInt()) },
            enabled = enabled,
        )
        PingSliderRow(
            label = stringResource(R.string.ping_ttl_label, ttl),
            value = ttl.toFloat(),
            valueRange = 1f..255f,
            steps = 31,
            onValueChange = { onTtlChange(it.toInt()) },
            enabled = enabled,
        )
        PingSliderRow(
            label = stringResource(R.string.ping_interval_label, intervalMs),
            // 99 steps of 100 ms: 100 ms to 10 s in round values (V5-06).
            value = intervalMs.toFloat(),
            valueRange = 100f..10_000f,
            steps = 98,
            onValueChange = { onIntervalChange(it.toInt()) },
            enabled = enabled,
        )
        TextButton(
            onClick = onResetAdvanced,
            enabled = enabled,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(stringResource(R.string.ping_reset_advanced))
        }
    }
}

@Composable
private fun PingSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    sliderTestTag: String? = null,
) {
    Column {
        // The slider announces the label itself, so the visible text is not read a second time.
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = sliderColorsFor(steps),
            enabled = enabled,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
                    .then(if (sliderTestTag == null) Modifier else Modifier.testTag(sliderTestTag)),
        )
    }
}

@Composable
private fun PingTimeoutRow(
    timeoutMs: Int,
    onTimeoutChange: (Int) -> Unit,
    enabled: Boolean,
) {
    Column {
        Text(
            text = stringResource(R.string.ping_timeout_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            pingTimeoutOptions(timeoutMs).forEach { ms ->
                FilterChip(
                    selected = timeoutMs == ms,
                    onClick = { if (enabled) onTimeoutChange(ms) },
                    label = { Text(pingTimeoutLabel(ms)) },
                    enabled = enabled,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PingIdlePanel(
    hasHost: Boolean,
    gateway: String?,
    onQuickTarget: (String) -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.NetworkCheck,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(48.dp),
            )
            // The copy follows the field: a filled host is not "missing" (PHA-06).
            Text(
                text = stringResource(if (hasHost) R.string.ping_idle_ready_title else R.string.ping_idle_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(if (hasHost) R.string.ping_idle_ready_subtitle else R.string.ping_idle_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.ping_quick_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val targets =
                    buildList {
                        gateway?.let { add(stringResource(R.string.ping_quick_router) + " · " + it to it) }
                        add(stringResource(R.string.ping_quick_internet) to "1.1.1.1")
                        add(stringResource(R.string.ping_quick_dns) to "google.com")
                    }
                targets.forEach { (label, target) ->
                    SuggestionChip(
                        onClick = hapticAction { onQuickTarget(target) },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.ping_quick_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PingRunningPanel(state: PingUiState.Running) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Progress / counter card
        PingProgressCard(state)

        // Live RTT chart (rolling window in continuous mode)
        if (state.packets.any { it.rtTimeMs != null }) {
            RttChartCard(
                packets = state.packets,
                totalSent = if (state.isContinuous) state.pingsSent else state.packets.size,
            )
        }

        // Live packet list, bounded to the rolling window in continuous mode
        if (state.packets.isNotEmpty()) {
            PingLivePacketsCard(state)
        }
    }
}

@Composable
private fun PingProgressCard(state: PingUiState.Running) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        if (state.isContinuous) {
                            stringResource(R.string.ping_continuous_running_title)
                        } else {
                            stringResource(R.string.ping_running_title)
                        },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (state.isContinuous) {
                    Text(
                        text = stringResource(R.string.ping_pings_sent, state.pingsSent),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.ping_progress_format, state.packets.size, state.totalCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (!state.isContinuous) {
                LinearProgressIndicator(
                    progress = { state.packets.size.toFloat() / state.totalCount.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.packets.isNotEmpty()) {
                val liveStats = state.stats ?: PingStats.compute(state.packets)
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                PingLiveStatsRow(liveStats)
            }
        }
    }
}

@Composable
private fun PingLiveStatsRow(liveStats: PingStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        val lossColor =
            if (liveStats.lossPercent == 0f) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.error
            }
        LiveStatLabel(
            label = stringResource(R.string.ping_packet_loss),
            value = pingLossLabel(liveStats.lossPercent),
            color = lossColor,
        )
        if (liveStats.received > 0) {
            LiveStatLabel(stringResource(R.string.ping_rtt_min), "${liveStats.minMs} ms")
            LiveStatLabel(stringResource(R.string.ping_rtt_avg), "${"%.0f".format(liveStats.avgMs)} ms")
            LiveStatLabel(stringResource(R.string.ping_rtt_max), "${liveStats.maxMs} ms")
        }
    }
}

@Composable
private fun PingLivePacketsCard(state: PingUiState.Running) {
    val displayLimit = PING_ROLLING_WINDOW
    val displayPackets = if (state.isContinuous) state.packets.takeLast(displayLimit) else state.packets
    val maxRtt = displayPackets.mapNotNull { it.rtTimeMs }.maxOrNull() ?: 0L
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.ping_result_header),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (state.isContinuous && state.pingsSent > displayLimit) {
                Text(
                    text = stringResource(R.string.ping_showing_recent, displayLimit, state.pingsSent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(displayPackets, key = { it.sequence }) { packet -> PacketRow(packet, maxRttMs = maxRtt) }
            }
        }
    }
}

@Composable
private fun PingFinishedPanel(
    state: PingUiState.Finished,
    currentHost: String,
    currentMethod: PingMethod,
    currentPortText: String,
    onToggleRaw: () -> Unit,
    onClear: () -> Unit,
    onTrySuggestion: (PingSuggestion) -> Unit,
) {
    val result = state.result
    val config = state.config
    val runMethod = config?.method ?: result.engine.pingMethod()
    val runPort = config?.port
    val methodChip = pingMethodChipText(runMethod, runPort, pingHttpMethodOf(result.packets))
    val context = LocalContext.current
    val shareSubject = stringResource(R.string.share_subject_ping, result.host)
    val shareSummary =
        stringResource(
            R.string.ping_share_summary,
            result.host,
            result.stats.sent,
            result.stats.received,
            result.stats.lossPercent,
        )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.interrupted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag(PingScreenTestTags.INTERRUPTED_BANNER),
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.ping_interrupted_banner, result.stats.sent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (result.host != currentHost) {
            Text(
                text = stringResource(R.string.ping_stale_result, result.host),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(PingScreenTestTags.STALE_RESULT),
            )
        } else if (config != null && pingMethodChanged(config, currentMethod, currentPortText)) {
            Text(
                text =
                    stringResource(
                        R.string.ping_method_stale_result,
                        methodChip,
                        pingMethodTargetText(currentMethod, pingPortOrNull(currentPortText)),
                    ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(PingScreenTestTags.STALE_METHOD),
            )
        }
        pingVerdict(result.stats, state.interrupted, runMethod, result.packets)?.let { verdict ->
            PingVerdictCard(
                verdict = verdict,
                suggestion = pingSuggestion(result.stats, state.interrupted, runMethod, runPort, result.host),
                onTrySuggestion = onTrySuggestion,
            )
        }
        // Stats card
        StatsCard(
            stats = result.stats,
            interrupted = state.interrupted,
            statusMix = pingHttpStatusMix(result.packets),
        )
        HostNextStepsRow(
            host = result.host,
            source = ToolSource.PING,
            steps = listOf(NextStep.PORTS, NextStep.HTTP, NextStep.TLS, NextStep.WATCH),
        )
        Text(
            text = stringResource(result.engine.engineLabelRes()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (runMethod != PingMethod.ICMP) {
            Text(
                text = stringResource(R.string.ping_method_setup_footnote),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // RTT chart
        if (result.packets.any { it.rtTimeMs != null }) {
            RttChartCard(packets = result.packets, totalSent = result.stats.sent)
        }

        // Packet list card
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ping_result_header),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    PingMethodChip(methodChip)
                }
                if (result.packets.size < result.stats.sent) {
                    Text(
                        text =
                            stringResource(
                                R.string.ping_showing_recent,
                                result.packets.size,
                                result.stats.sent,
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val maxRtt = result.packets.mapNotNull { it.rtTimeMs }.maxOrNull() ?: 0L
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(result.packets, key = { it.sequence }) { packet ->
                        PacketRow(packet, maxRttMs = maxRtt)
                    }
                }
            }
        }

        // Raw output toggle
        RawOutputCard(
            rawOutput = result.rawOutput,
            showRaw = state.showRaw,
            onToggle = onToggleRaw,
        )

        Text(
            text = stringResource(R.string.ping_export_csv_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Copy sends the CSV; Share sends the session CSV file when there is one, else the same CSV as text.
        ResultActionsRow(
            copyText = PingCsvSerializer.serialize(result),
            onShare = {
                val logFile = state.sessionLogFile
                if (logFile != null) {
                    context.shareCsvFile(logFile, shareSubject, shareSummary)
                } else {
                    context.shareText(
                        text = PingCsvSerializer.serialize(result),
                        subject = shareSubject,
                    )
                }
            },
        )
        FilledTonalButton(
            onClick = onClear,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Clear, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.clear))
        }
    }
}

@Composable
private fun PingErrorPanel(
    message: String,
    onRetry: () -> Unit,
    onClear: () -> Unit,
) {
    ToolErrorCard(
        title = stringResource(R.string.ping_error_title),
        message = message,
    ) {
        ToolRetryButton(text = stringResource(R.string.ping_retry), onClick = onRetry)
        TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
    }
}

@Composable
private fun StatsCard(
    stats: PingStats,
    interrupted: Boolean = false,
    /** HTTP status codes of the replies ("200 ×9 · 503 ×1"); null for other methods. */
    statusMix: String? = null,
) {
    val animLoss = stats.lossPercent
    val animMin = stats.minMs.toFloat()
    val animAvg = stats.avgMs.toFloat()
    val animMax = stats.maxMs.toFloat()
    val animJitter = stats.jitterMs.toFloat()

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.ping_stats_header),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Packet counts row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                StatItem(
                    label = stringResource(R.string.ping_packets_sent),
                    value = "${stats.sent}",
                    color = MaterialTheme.colorScheme.onSurface,
                )
                StatItem(
                    label = stringResource(R.string.ping_packets_received),
                    value = "${stats.received}",
                    // Received is a count, not a verdict: loss carries the warning colour (PHA-14).
                    color = MaterialTheme.colorScheme.onSurface,
                )
                StatItem(
                    label = stringResource(R.string.ping_packet_loss),
                    value = pingLossLabel(animLoss),
                    // Red is reserved for loss; a clean run reads as neutral, not as a success colour.
                    color =
                        when {
                            interrupted -> MaterialTheme.colorScheme.onSurfaceVariant
                            stats.lossPercent == 0f -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.error
                        },
                )
            }
            if (stats.received > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(12.dp))
                // RTT stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatItem(
                        label = stringResource(R.string.ping_rtt_min),
                        value = "${animMin.toLong()}",
                        unit = stringResource(R.string.ping_ms_suffix),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatItem(
                        label = stringResource(R.string.ping_rtt_avg),
                        value = "${"%.1f".format(animAvg)}",
                        unit = stringResource(R.string.ping_ms_suffix),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatItem(
                        label = stringResource(R.string.ping_rtt_max),
                        value = "${animMax.toLong()}",
                        unit = stringResource(R.string.ping_ms_suffix),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatItem(
                        label = stringResource(R.string.ping_rtt_jitter),
                        value = "${"%.1f".format(animJitter)}",
                        unit = stringResource(R.string.ping_ms_suffix),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (statusMix != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().testTag(PingScreenTestTags.STATUS_MIX),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ping_method_status_mix_label),
                        style = MonoText.label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = statusMix,
                        style = MonoText.body,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    color: Color,
    unit: String = "",
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
            Text(
                text = value,
                style = MonoText.figure,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = color.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun LiveStatLabel(
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MonoText.figure, fontWeight = FontWeight.SemiBold, color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.6f))
    }
}

@Composable
private fun RttChartCard(
    packets: List<PingPacketResult>,
    totalSent: Int,
) {
    val successfulPackets = packets.filter { it.status == PingStatus.SUCCESS && it.rtTimeMs != null }
    val successfulRtts = successfulPackets.mapNotNull { it.rtTimeMs }
    if (successfulRtts.isEmpty()) return

    val minRtt = successfulRtts.minOrNull() ?: return
    val measuredMaxRtt = successfulRtts.maxOrNull() ?: return
    val maxRtt = measuredMaxRtt.coerceAtLeast(1L)
    val averageRtt = successfulRtts.average()
    val failedMarkerCount = packets.count { it.status != PingStatus.SUCCESS || it.rtTimeMs == null }
    val chartDescription =
        stringResource(
            R.string.ping_chart_a11y,
            successfulRtts.size,
            0,
            maxRtt,
            stringResource(R.string.ping_rtt_min),
            minRtt,
            stringResource(R.string.ping_rtt_avg),
            averageRtt,
            stringResource(R.string.ping_rtt_max),
            measuredMaxRtt,
            pluralStringResource(
                R.plurals.ping_chart_failed_markers,
                failedMarkerCount,
                failedMarkerCount,
            ),
        )

    val primaryColor = MaterialTheme.colorScheme.primary
    val successColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = labelColor)
    val density = LocalDensity.current
    val leftPad = with(density) { 42.dp.toPx() }
    val edgePad = with(density) { 8.dp.toPx() }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.ping_chart_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (totalSent > packets.size) {
                Text(
                    text = stringResource(R.string.ping_chart_window, packets.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .semantics { contentDescription = chartDescription },
            ) {
                val chartWidth = size.width
                val chartHeight = size.height

                // Grid lines + Y-axis labels
                val gridLines = 4
                repeat(gridLines) { i ->
                    val y = edgePad + (chartHeight - 2 * edgePad) * i / (gridLines - 1)
                    drawLine(
                        color = surfaceColor,
                        start = Offset(leftPad, y),
                        end = Offset(chartWidth - edgePad, y),
                        strokeWidth = 1f,
                    )
                    val rttAtLine = maxRtt * (gridLines - 1 - i) / (gridLines - 1)
                    val labelText = pingAxisLabel(rttAtLine.toFloat(), "ms")
                    val measured = textMeasurer.measure(labelText, style = labelStyle)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(0f, y - measured.size.height / 2f),
                    )
                }

                // Keep each contiguous success run separate so a line never bridges lost packets.
                val chartSegments = pingChartSuccessSegments(packets)
                chartSegments.forEach { segment ->
                    val points =
                        segment.map { sample ->
                            val x =
                                leftPad + (chartWidth - leftPad - edgePad) * sample.packetIndex /
                                    (packets.size - 1).coerceAtLeast(1)
                            val y =
                                chartHeight - edgePad - (sample.rttMs.toFloat() / maxRtt) *
                                    (chartHeight - 2 * edgePad)
                            Offset(x, y)
                        }

                    if (points.size >= 2) {
                        val fillPath =
                            Path().apply {
                                moveTo(points.first().x, chartHeight - edgePad)
                                points.forEach { lineTo(it.x, it.y) }
                                lineTo(points.last().x, chartHeight - edgePad)
                                close()
                            }
                        drawPath(
                            path = fillPath,
                            brush =
                                Brush.verticalGradient(
                                    colors = listOf(primaryColor.copy(alpha = 0.3f), Color.Transparent),
                                    startY = 0f,
                                    endY = chartHeight,
                                ),
                        )
                        val linePath =
                            Path().apply {
                                moveTo(points.first().x, points.first().y)
                                points.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                        drawPath(
                            path = linePath,
                            color = primaryColor,
                            style = Stroke(width = 2.5f, cap = StrokeCap.Round),
                        )
                    }
                }

                // Dots per packet
                packets.forEachIndexed { index, packet ->
                    val x = leftPad + (chartWidth - leftPad - edgePad) * index / (packets.size - 1).coerceAtLeast(1)
                    val rtt = packet.rtTimeMs
                    val isSuccessfulResponse = packet.status == PingStatus.SUCCESS && rtt != null
                    val dotColor = if (isSuccessfulResponse) successColor else errorColor
                    val y =
                        if (packet.status == PingStatus.SUCCESS && rtt != null) {
                            chartHeight - edgePad - (rtt.toFloat() / maxRtt) * (chartHeight - 2 * edgePad)
                        } else {
                            // Failed probes sit on the top edge so they never read as a 0 ms sample.
                            edgePad
                        }
                    drawCircle(color = dotColor, radius = 5f, center = Offset(x, y))
                    drawCircle(color = dotColor.copy(alpha = 0.3f), radius = 9f, center = Offset(x, y))
                }
            }
        }
    }
}

@Composable
private fun PacketRow(
    packet: PingPacketResult,
    maxRttMs: Long,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sequence badge
        Box(
            modifier =
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        when (packet.status) {
                            PingStatus.SUCCESS -> MaterialTheme.colorScheme.primaryContainer
                            PingStatus.TIMEOUT -> MaterialTheme.colorScheme.surfaceVariant
                            PingStatus.UNREACHABLE -> MaterialTheme.colorScheme.tertiaryContainer
                            PingStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${packet.sequence}",
                style = MaterialTheme.typography.labelSmall,
                color =
                    when (packet.status) {
                        PingStatus.SUCCESS -> MaterialTheme.colorScheme.onPrimaryContainer
                        PingStatus.TIMEOUT -> MaterialTheme.colorScheme.onSurfaceVariant
                        PingStatus.UNREACHABLE -> MaterialTheme.colorScheme.onTertiaryContainer
                        PingStatus.ERROR -> MaterialTheme.colorScheme.onErrorContainer
                    },
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        // Status / RTT
        when (packet.status) {
            PingStatus.SUCCESS -> {
                Text(
                    text =
                        "${pingRowRtt(packet.rtTimeMs, packet.rtTimeMicros) ?: stringResource(R.string.ping_rtt_sub_ms)} " +
                            stringResource(R.string.ping_ms_suffix),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                packet.httpStatus?.let { code ->
                    PingHttpStatusBadge(code)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                // Bar scaled to the slowest packet in the list
                val rtRatio = pingBarFraction(packet.rtTimeMs ?: 0L, maxRttMs)
                Box(
                    modifier =
                        Modifier
                            .width(80.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth(rtRatio.coerceAtLeast(0.04f))
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary,
                                        ),
                                    ),
                                ),
                    )
                }
            }

            PingStatus.TIMEOUT -> {
                Text(
                    text = stringResource(R.string.ping_timeout_label_result),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )
            }

            PingStatus.UNREACHABLE -> {
                Text(
                    text = packet.errorMessage ?: stringResource(R.string.ping_unreachable_label_result),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            PingStatus.ERROR -> {
                Text(
                    text = packet.errorMessage ?: stringResource(R.string.ping_error_label_result),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RawOutputCard(
    rawOutput: String,
    showRaw: Boolean,
    onToggle: () -> Unit,
) {
    val copyRaw = rememberCopyWithFeedback()

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.ping_raw_output),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row {
                    if (showRaw) {
                        TextButton(onClick = { copyRaw(rawOutput) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.ping_copy_raw))
                        }
                    }
                    IconButton(onClick = onToggle) {
                        Icon(
                            if (showRaw) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = stringResource(if (showRaw) R.string.action_collapse else R.string.action_expand),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showRaw) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        RawOutputText(rawOutput)
                    }
                }
            }
        }
    }
}

/** Long lines scroll sideways; the faded edge shows that more of the line follows. */
@Composable
private fun RawOutputText(rawOutput: String) {
    val rawScroll = rememberScrollState()
    SelectionContainer {
        Text(
            text = rawOutput,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier
                    .scrollEdgeFade(
                        canScrollBackward = rawScroll.canScrollBackward,
                        canScrollForward = rawScroll.canScrollForward,
                    ).padding(12.dp)
                    .horizontalScroll(rawScroll),
        )
    }
}

@Composable
private fun PingVerdictCard(
    verdict: PingVerdict,
    suggestion: PingSuggestion? = null,
    onTrySuggestion: (PingSuggestion) -> Unit = {},
) {
    val isProblem = verdict.level == PingVerdictLevel.POOR || verdict.level == PingVerdictLevel.UNREACHABLE
    val accent = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag(PingScreenTestTags.VERDICT),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (isProblem) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp),
            )
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.ping_verdict_title),
                    style = MonoText.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(verdict.headline),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(verdict.advice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (suggestion != null) {
                    FilledTonalButton(
                        onClick = hapticAction { onTrySuggestion(suggestion) },
                        modifier =
                            Modifier
                                .padding(top = 4.dp)
                                .heightIn(min = 48.dp)
                                .testTag(PingScreenTestTags.SUGGESTION),
                    ) {
                        Text(stringResource(suggestion.labelRes()))
                    }
                }
            }
        }
    }
}

/** How the result was measured, as a small mono chip: "ICMP", "TCP · 443", "HTTP · HEAD". */
@Composable
private fun PingMethodChip(text: String) {
    val description = stringResource(R.string.ping_method_result_chip_cd, text)
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        shape = RoundedCornerShape(percent = 50),
        modifier =
            Modifier
                .testTag(PingScreenTestTags.METHOD_CHIP)
                .clearAndSetSemantics { contentDescription = description },
    ) {
        Text(
            text = text,
            style = MonoText.label,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
