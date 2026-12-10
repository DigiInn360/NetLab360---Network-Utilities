@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.digiinn360.netlab.app.ui.screens.watcher

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.AppModalBottomSheet
import com.digiinn360.netlab.app.ui.components.HostNextStepsRow
import com.digiinn360.netlab.app.ui.components.NextStep
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.navigation.ToolSource
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.core.network.watcher.WatchCheck
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatcherMath

/** DESIGN.md: 10dp inner tiles inside 14dp cards. */
private val InnerTileShape = RoundedCornerShape(10.dp)

/** Detail sheet for one target: stats, actions, hand-off to other tools, and recent history. */
@Composable
internal fun WatcherDetailSheet(
    target: WatchTarget,
    checking: Boolean,
    nowMillis: Long,
    onCheckNow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetAlerts: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.m)
                    .padding(bottom = AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s + AppSpacing.xs),
        ) {
            DetailHeader(target, checking)
            DetailStats(target)
            LatencySparkline(
                history = target.history,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(DETAIL_SPARKLINE_HEIGHT_DP.dp),
            )
            DetailActions(checking = checking, onCheckNow = onCheckNow, onEdit = onEdit, onDelete = onDelete)
            PauseRow(enabled = target.enabled, onChange = onSetEnabled)
            AlertsRow(enabled = target.alertsEnabled, onChange = onSetAlerts)
            HostNextStepsRow(
                host = target.host,
                source = ToolSource.WATCHER,
                steps = listOf(NextStep.PING, NextStep.PORTS, NextStep.HTTP),
            )
            HorizontalDivider()
            Text(
                text = stringResource(R.string.watcher_detail_history),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            HistoryList(target.history, nowMillis)
        }
    }
}

private const val DETAIL_SPARKLINE_HEIGHT_DP = 48

@Composable
private fun DetailHeader(
    target: WatchTarget,
    checking: Boolean,
) {
    val display = displayStateOf(target, checking)
    val stateLabel = stringResource(display.labelRes())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { stateDescription = stateLabel },
    ) {
        WatchStatusDot(display, dotSize = 14.dp)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = AppSpacing.s),
        ) {
            Text(
                text = target.displayName,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (target.method == WatchMethod.HTTP) target.url else target.host,
                style = MonoText.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        WatchMethodChip(target)
    }
}

@Composable
private fun DetailStats(target: WatchTarget) {
    val uptime = WatcherMath.uptimePercent(target.history)
    val average = WatcherMath.averageLatencyMs(target.history)
    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.s)) {
        StatTile(
            label = stringResource(R.string.watcher_detail_uptime),
            value =
                if (uptime != null) {
                    stringResource(R.string.watcher_uptime, formatUptime(uptime))
                } else {
                    stringResource(R.string.watcher_uptime_none)
                },
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = stringResource(R.string.watcher_detail_avg_latency),
            value =
                if (average != null) {
                    stringResource(R.string.watcher_latency_ms, average.toInt())
                } else {
                    stringResource(R.string.watcher_latency_none)
                },
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = stringResource(R.string.watcher_detail_interval),
            value = stringResource(target.interval.labelRes()),
            modifier = Modifier.weight(1f),
        )
    }
    if (target.method == WatchMethod.HTTP) {
        val expects = stringResource(R.string.watcher_detail_expected_status, target.statusMin, target.statusMax)
        val contains =
            target.bodyContains
                .takeIf { it.isNotBlank() }
                ?.let { stringResource(R.string.watcher_detail_body_contains, it) }
        Text(
            text = listOfNotNull(expects, contains).joinToString(stringResource(R.string.watcher_summary_separator)),
            style = MonoText.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(InnerTileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(AppSpacing.s + AppSpacing.xs)
                .semantics(mergeDescendants = true) {},
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoText.figure, maxLines = 1)
    }
}

@Composable
private fun DetailActions(
    checking: Boolean,
    onCheckNow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = hapticAction(onCheckNow),
            enabled = !checking,
            modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
        ) {
            AnimatedContent(
                targetState = checking,
                transitionSpec = { fadeIn(AppMotion.enter()) togetherWith fadeOut(AppMotion.exit()) },
                label = "watcher-check-now",
            ) { running ->
                if (running) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.width(AppSpacing.s))
            Text(stringResource(R.string.watcher_detail_check_now))
        }
        OutlinedButton(onClick = onEdit, modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(AppSpacing.xs))
            Text(stringResource(R.string.watcher_detail_edit))
        }
        Spacer(Modifier.weight(1f))
        val deleteLabel = stringResource(R.string.watcher_detail_delete)
        TextButton(
            onClick = onDelete,
            modifier =
                Modifier
                    .heightIn(min = WatcherMinTouchTarget)
                    .semantics { contentDescription = deleteLabel },
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PauseRow(
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val stateText = stringResource(if (enabled) R.string.watcher_form_enabled_label else R.string.watcher_state_paused)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = WatcherMinTouchTarget)
                .toggleable(value = enabled, role = Role.Switch, onValueChange = onChange)
                .semantics { stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.watcher_form_enabled_label), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.watcher_form_enabled_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}

/** Mutes this target's notifications; checks and history continue. Links to the channel's sound settings. */
@Composable
private fun AlertsRow(
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val stateText =
        stringResource(if (enabled) R.string.watcher_detail_alerts_label else R.string.watcher_detail_alerts_muted)
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = WatcherMinTouchTarget)
                    .toggleable(value = enabled, role = Role.Switch, onValueChange = onChange)
                    .semantics { stateDescription = stateText },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.watcher_detail_alerts_label), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(R.string.watcher_detail_alerts_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = enabled, onCheckedChange = null)
        }
        TextButton(
            onClick = { openWatcherChannelSettings(context) },
            modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
        ) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(AppSpacing.s))
            Text(stringResource(R.string.watcher_detail_sound_link))
        }
    }
}

@Composable
private fun HistoryList(
    history: List<WatchCheck>,
    nowMillis: Long,
) {
    if (history.isEmpty()) {
        Text(
            text = stringResource(R.string.watcher_detail_history_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val resources = LocalContext.current.resources
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        history.asReversed().forEach { check ->
            val whenText = relativeTimeText(resources, check.timestampMillis, nowMillis)
            val detail =
                if (check.up) {
                    check.latencyMs?.let { stringResource(R.string.watcher_latency_ms, it.toInt()) }
                        ?: stringResource(R.string.watcher_state_up)
                } else {
                    failureText(resources, check)
                }
            val rowDescription =
                stringResource(
                    if (check.up) R.string.watcher_history_row_up else R.string.watcher_history_row_down,
                    whenText,
                    detail,
                )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) { contentDescription = rowDescription },
            ) {
                WatchStatusDot(if (check.up) WatchDisplayState.UP else WatchDisplayState.DOWN, dotSize = 8.dp)
                Text(
                    text = whenText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(horizontal = AppSpacing.s),
                )
                Text(
                    text = detail,
                    style = MonoText.body,
                    color = if (check.up) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
