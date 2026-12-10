package com.digiinn360.netlab.app.ui.screens.watcher

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.HelpSection
import com.digiinn360.netlab.app.ui.components.ToolAnnouncementPhase
import com.digiinn360.netlab.app.ui.components.ToolErrorCard
import com.digiinn360.netlab.app.ui.components.ToolHelpSheet
import com.digiinn360.netlab.app.ui.components.ToolHeroHeader
import com.digiinn360.netlab.app.ui.components.ToolRetryButton
import com.digiinn360.netlab.app.ui.components.ToolStateAnnouncer
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.components.rememberReducedMotion
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.AppShapes
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.core.domain.WatchTargetDraft
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import kotlinx.coroutines.delay

@Composable
fun WatcherScreen(viewModel: WatcherViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val announcementPhase = watcherAnnouncementPhase(uiState)
    ToolStateAnnouncer(stringResource(R.string.watcher_screen_title), announcementPhase)
    val form by viewModel.formController.form.collectAsStateWithLifecycle()
    val gateway by viewModel.gateway.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val batteryOptimized = rememberBatteryOptimized()
    val context = LocalContext.current

    // Live checks run only while the screen is on screen; the background worker covers the rest.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> viewModel.onScreenVisible(true)
                    Lifecycle.Event.ON_STOP -> viewModel.onScreenVisible(false)
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onScreenVisible(false)
        }
    }

    val alerts = rememberWatcherAlertsAccess(onDenied = viewModel::dismissAlertsPrompt)
    val reducedMotion = rememberReducedMotion()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val routerName = stringResource(R.string.watcher_router_name)
    val controller = viewModel.formController
    val onAddRouter: (() -> Unit)? =
        gateway?.let { ip -> { controller.openAdd(WatchTargetDraft(name = routerName, host = ip)) } }
    val onAddWebsite = { controller.openAdd(WatchTargetDraft(method = WatchMethod.HTTP)) }

    AnimatedVisibility(
        visible = visible,
        enter =
            if (reducedMotion) {
                fadeIn(AppMotion.enter())
            } else {
                fadeIn(AppMotion.enter()) + slideInVertically(AppMotion.enter()) { it / 8 }
            },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(AppSpacing.screenPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.cardGap),
        ) {
            ToolHeroHeader(
                title = stringResource(R.string.watcher_screen_title),
                subtitle = stringResource(R.string.watcher_screen_subtitle),
                icon = Icons.Default.Visibility,
                onHelpClick = { showHelp = true },
            )
            WatcherNoticeBanner(notice = notice, reducedMotion = reducedMotion, onShown = viewModel::consumeNotice)
            AnimatedContent(
                targetState = uiState.phase,
                transitionSpec = {
                    (fadeIn(AppMotion.enter()) + slideInVertically(AppMotion.enter()) { it / 12 }) togetherWith
                        fadeOut(AppMotion.exit())
                },
                label = "watcher-phase",
            ) { phase ->
                when (phase) {
                    WatcherPhase.LOADING -> {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.cardGap)) {
                            val loadingLabel = stringResource(R.string.watcher_loading)
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier =
                                        Modifier
                                            .size(28.dp)
                                            .semantics { contentDescription = loadingLabel },
                                )
                            }
                            repeat(SKELETON_CARDS) { WatcherSkeletonCard() }
                        }
                    }

                    WatcherPhase.ERROR -> {
                        ToolErrorCard(
                            title = stringResource(R.string.watcher_load_error_title),
                            message = stringResource(R.string.watcher_load_error_body),
                        ) {
                            ToolRetryButton(
                                text = stringResource(R.string.watcher_retry),
                                onClick = viewModel::retryLoad,
                            )
                        }
                    }

                    WatcherPhase.EMPTY -> {
                        WatcherEmptyState(
                            onAddRouter = onAddRouter,
                            onAddWebsite = onAddWebsite,
                            onAddCustom = { controller.openAdd() },
                        )
                    }

                    WatcherPhase.LIST -> {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.cardGap)) {
                            WatcherSummaryStrip(state = uiState, onCheckAll = viewModel::checkAllNow)
                            when {
                                alerts.allowed -> {
                                    Unit
                                }

                                alerts.canAsk && !uiState.alertsPromptDismissed -> {
                                    WatcherAlertsPromptCard(
                                        onAllow = alerts.request,
                                        onNotNow = viewModel::dismissAlertsPrompt,
                                    )
                                }

                                else -> {
                                    WatcherAlertsOffNote(onTurnOn = alerts.openSettings)
                                }
                            }
                            if (uiState.backgroundActive && batteryOptimized && !uiState.batteryNoteDismissed) {
                                WatcherBatteryNoteCard(
                                    onOpenSettings = { openBatterySettings(context) },
                                    onDismiss = viewModel::dismissBatteryNote,
                                )
                            }
                            WatcherListHeader(onAdd = { controller.openAdd() })
                            uiState.targets.forEach { target ->
                                key(target.id) {
                                    WatcherTargetCard(
                                        target = target,
                                        checking = target.id in uiState.checking,
                                        nowMillis = uiState.nowMillis,
                                        onClick = { selectedId = target.id },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = uiState.targets.firstOrNull { it.id == selectedId }
    if (selected != null && form == null) {
        WatcherDetailSheet(
            target = selected,
            checking = selected.id in uiState.checking,
            nowMillis = uiState.nowMillis,
            onCheckNow = { viewModel.checkNow(selected.id) },
            onEdit = {
                selectedId = null
                controller.openEdit(selected)
            },
            onDelete = { pendingDeleteId = selected.id },
            onSetEnabled = { enabled -> viewModel.setEnabled(selected.id, enabled) },
            onSetAlerts = { enabled -> viewModel.setAlertsEnabled(selected.id, enabled) },
            onDismiss = { selectedId = null },
        )
    }

    form?.let { current ->
        WatcherFormSheet(
            form = current,
            onEdit = controller::update,
            onMethodChange = controller::setMethod,
            onSave = viewModel::saveForm,
            onDismiss = controller::dismiss,
            presets = WatcherPresets.forGateway(gateway),
            onPreset = controller::applyPreset,
        )
    }

    uiState.targets.firstOrNull { it.id == pendingDeleteId }?.let { target ->
        WatcherDeleteDialog(
            name = target.displayName,
            onConfirm = {
                viewModel.deleteTarget(target.id)
                pendingDeleteId = null
                selectedId = null
            },
            onDismiss = { pendingDeleteId = null },
        )
    }

    if (showHelp) {
        WatcherHelpSheet(onDismiss = { showHelp = false })
    }
}

private const val SKELETON_CARDS = 2

/** How long the save confirmation stays before it fades out. */
private const val NOTICE_MILLIS = 3_000L

/**
 * Short confirmation after the form is saved ("Added. Checking now…"). Announced politely and
 * cleared after [NOTICE_MILLIS]; the last text is kept while it fades out.
 */
@Composable
private fun WatcherNoticeBanner(
    notice: WatcherNotice?,
    reducedMotion: Boolean,
    onShown: () -> Unit,
) {
    var lastNotice by remember { mutableStateOf<WatcherNotice?>(null) }
    val shown = notice ?: lastNotice
    LaunchedEffect(notice) {
        if (notice != null) {
            lastNotice = notice
            delay(NOTICE_MILLIS)
            onShown()
        }
    }
    AnimatedVisibility(
        visible = notice != null,
        enter =
            if (reducedMotion) {
                fadeIn(AppMotion.enter())
            } else {
                fadeIn(AppMotion.enter()) + expandVertically(AppMotion.enter())
            },
        exit =
            if (reducedMotion) {
                fadeOut(AppMotion.exit())
            } else {
                fadeOut(AppMotion.exit()) + shrinkVertically(AppMotion.exit())
            },
    ) {
        val textRes =
            when (shown) {
                WatcherNotice.ADDED_CHECKING -> R.string.watcher_notice_added
                WatcherNotice.SAVED_CHECKING -> R.string.watcher_notice_saved_checking
                WatcherNotice.SAVED, null -> R.string.watcher_notice_saved
            }
        Surface(
            shape = AppShapes.pill,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = AppSpacing.m, vertical = AppSpacing.s),
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.s))
                Text(
                    text = stringResource(textRes),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

@Composable
private fun WatcherHelpSheet(onDismiss: () -> Unit) {
    ToolHelpSheet(
        title = stringResource(R.string.watcher_screen_title),
        conceptHeading = stringResource(R.string.watcher_help_concept_heading),
        conceptBody = stringResource(R.string.watcher_help_concept_body),
        sections =
            listOf(
                HelpSection(
                    heading = stringResource(R.string.watcher_help_methods_heading),
                    body = stringResource(R.string.watcher_help_methods_body),
                ),
                HelpSection(
                    heading = stringResource(R.string.watcher_help_background_heading),
                    body = stringResource(R.string.watcher_help_background_body),
                ),
            ),
        onDismiss = onDismiss,
    )
}

/** First-run state: teaches the tool in three steps and offers one-tap starting targets. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WatcherEmptyState(
    onAddRouter: (() -> Unit)?,
    onAddWebsite: () -> Unit,
    onAddCustom: () -> Unit,
) {
    val glow = MaterialTheme.colorScheme.primary
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = WatcherCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        // DESIGN.md: the radial radar glow is the only gradient.
                        drawRect(
                            Brush.radialGradient(
                                listOf(glow.copy(alpha = GLOW_ALPHA), Color.Transparent),
                                center = Offset(size.width * GLOW_X, 0f),
                                radius = size.width * GLOW_RADIUS,
                            ),
                        )
                    }.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.m),
        ) {
            Text(
                text = stringResource(R.string.watcher_empty_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            listOf(
                R.string.watcher_empty_step_1,
                R.string.watcher_empty_step_2,
                R.string.watcher_empty_step_3,
            ).forEachIndexed { index, res -> EmptyStep(number = index + 1, text = stringResource(res)) }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                if (onAddRouter != null) {
                    AssistChip(
                        onClick = hapticAction(onAddRouter),
                        label = { Text(stringResource(R.string.watcher_quick_router)) },
                        leadingIcon = { Icon(Icons.Default.Router, null, Modifier.size(AssistChipDefaults.IconSize)) },
                        modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                    )
                }
                AssistChip(
                    onClick = hapticAction(onAddWebsite),
                    label = { Text(stringResource(R.string.watcher_quick_website)) },
                    leadingIcon = { Icon(Icons.Default.Language, null, Modifier.size(AssistChipDefaults.IconSize)) },
                    modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                )
            }
            FilledTonalButton(
                onClick = hapticAction(onAddCustom),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = WatcherMinTouchTarget),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.s))
                Text(stringResource(R.string.watcher_add_target))
            }
        }
    }
}

private const val GLOW_ALPHA = 0.16f
private const val GLOW_X = 0.9f
private const val GLOW_RADIUS = 0.8f

@Composable
private fun EmptyStep(
    number: Int,
    text: String,
) {
    val stepLabel = stringResource(R.string.watcher_empty_step_number, number)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
        Box(
            modifier =
                Modifier
                    .size(STEP_BADGE_DP.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clearAndSetSemantics { contentDescription = stepLabel },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                style = MonoText.label,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.width(AppSpacing.s + AppSpacing.xs))
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

private const val STEP_BADGE_DP = 28

/** "4 up · 1 down" with the background-check status, and the Check all action. */
@Composable
private fun WatcherSummaryStrip(
    state: WatcherUiState,
    onCheckAll: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val summary = state.summary
    val backgroundText =
        when {
            !state.backgroundActive -> {
                stringResource(R.string.watcher_background_off)
            }

            state.lastBackgroundRunMillis != null -> {
                stringResource(
                    R.string.watcher_background_next,
                    relativeTimeText(resources, state.lastBackgroundRunMillis, state.nowMillis),
                )
            }

            else -> {
                stringResource(R.string.watcher_background_pending)
            }
        }
    val checking = state.checking.isNotEmpty()
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = WatcherCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier =
                        Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.s + AppSpacing.xs),
                ) {
                    SummaryCount(WatchDisplayState.UP, stringResource(R.string.watcher_summary_up, summary.up))
                    SummaryCount(WatchDisplayState.DOWN, stringResource(R.string.watcher_summary_down, summary.down))
                    if (summary.unknown > 0) {
                        SummaryCount(
                            WatchDisplayState.UNKNOWN,
                            stringResource(R.string.watcher_summary_unknown, summary.unknown),
                        )
                    }
                    if (summary.paused > 0) {
                        SummaryCount(
                            WatchDisplayState.PAUSED,
                            stringResource(R.string.watcher_summary_paused, summary.paused),
                        )
                    }
                }
                // A repeated action: the trigger itself does not animate, only its icon swaps.
                FilledTonalButton(
                    onClick = hapticAction(onCheckAll),
                    enabled = state.backgroundActive,
                    modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                ) {
                    if (checking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(AppSpacing.s))
                    Text(stringResource(R.string.watcher_check_all))
                }
            }
            Text(
                text = backgroundText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SummaryCount(
    state: WatchDisplayState,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        WatchStatusDot(state, dotSize = 8.dp)
        Text(text = text, style = MonoText.figure)
    }
}

@Composable
private fun WatcherListHeader(onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.watcher_list_title),
            style = MaterialTheme.typography.titleMedium,
            modifier =
                Modifier
                    .weight(1f)
                    .semantics { heading() },
        )
        OutlinedButton(onClick = onAdd, modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(AppSpacing.xs))
            Text(stringResource(R.string.watcher_add_target))
        }
    }
}

@Composable
private fun WatcherDeleteDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.watcher_delete_title, name)) },
        text = { Text(stringResource(R.string.watcher_delete_body)) },
        confirmButton = {
            TextButton(onClick = hapticAction(onConfirm), modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
                Text(stringResource(R.string.watcher_delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
                Text(stringResource(R.string.watcher_delete_cancel))
            }
        },
    )
}

/** Announces Watcher's checks to TalkBack: running while any target is being checked, and load errors. */
internal fun watcherAnnouncementPhase(uiState: WatcherUiState): ToolAnnouncementPhase? =
    when {
        uiState.phase == WatcherPhase.ERROR -> ToolAnnouncementPhase.ERROR
        uiState.checking.isNotEmpty() -> ToolAnnouncementPhase.RUNNING
        else -> null
    }
