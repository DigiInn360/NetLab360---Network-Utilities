@file:Suppress("FunctionNaming")

package com.digiinn360.netlab.app.ui.screens.upnp

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.RadarScope
import com.digiinn360.netlab.app.ui.components.ResultActionsRow
import com.digiinn360.netlab.app.ui.components.ToolErrorCard
import com.digiinn360.netlab.app.ui.components.ToolRetryButton
import com.digiinn360.netlab.app.ui.components.ToolTextField
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.theme.AppShapes
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.core.network.upnp.UpnpLimits

private const val MILLIS_PER_SECOND = 1_000L
private const val RING_ALPHA = 0.6f

/** Idle: what UPnP/DLNA is, how the scan works in three steps, and the same-Wi-Fi rule. */
@Composable
internal fun UpnpIdlePanel(modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier.fillMaxWidth(), shape = AppShapes.large) {
        Column(
            modifier = Modifier.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Text(stringResource(R.string.upnp_idle_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.upnp_idle_body), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.upnp_idle_steps_heading),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = AppSpacing.xs),
            )
            listOf(R.string.upnp_idle_step_1, R.string.upnp_idle_step_2, R.string.upnp_idle_step_3)
                .forEachIndexed { index, step -> UpnpNumberedStep(index + 1, step) }
            NoteRow(
                text = stringResource(R.string.upnp_idle_same_wifi),
                icon = {
                    Icon(Icons.Default.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                },
            )
        }
    }
}

/** One numbered step ("1", "2", "3") with its text; read by TalkBack as one item. */
@Composable
internal fun UpnpNumberedStep(
    number: Int,
    @StringRes text: Int,
    textColor: Color = Color.Unspecified,
) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.upnp_step_number, number),
                style = MonoText.label,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Text(
            stringResource(text),
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Scanning: the radar sweeps, each device heard lights a contact, and the count updates live. */
@Composable
internal fun UpnpScanningPanel(
    state: UpnpUiState,
    modifier: Modifier = Modifier,
) {
    val count = state.devices.size
    ElevatedCard(modifier = modifier.fillMaxWidth(), shape = AppShapes.large) {
        Row(
            modifier = Modifier.padding(AppSpacing.m).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadarScope(
                ringColor = MaterialTheme.colorScheme.primary.copy(alpha = RING_ALPHA),
                sweepColor = MaterialTheme.colorScheme.primary,
                contactColor = MaterialTheme.colorScheme.tertiary,
                contacts = state.devices.map { UpnpFormatting.radarContact(it.id) },
                modifier = Modifier.size(96.dp).clearAndSetSemantics {},
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(stringResource(R.string.upnp_scanning_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = pluralStringResource(R.plurals.upnp_scanning_count, count, count),
                    style = MonoText.figure,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text =
                        stringResource(
                            R.string.upnp_scanning_elapsed,
                            (minOf(state.elapsedMs, state.scanWindowMs) / MILLIS_PER_SECOND).toInt(),
                            (state.scanWindowMs / MILLIS_PER_SECOND).toInt(),
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { upnpScanProgress(state.elapsedMs, state.scanWindowMs) },
                    modifier = Modifier.fillMaxWidth().padding(top = AppSpacing.xs),
                )
            }
        }
    }
}

/**
 * Done with results: the count and scan time, Copy and Share for the listed devices, and a note
 * when the list is partial or filtered.
 */
@Composable
internal fun UpnpResultsHeader(
    state: UpnpUiState,
    visible: UpnpVisibleResults,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = state.devices.size
    val shown = visible.devices.size
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Text(
            text = pluralStringResource(R.plurals.upnp_results_heading, count, count),
            style = MaterialTheme.typography.titleMedium,
        )
        visible.scannedAt?.let { time ->
            Text(
                text = stringResource(R.string.upnp_scanned_at, time),
                style = MonoText.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (shown != count) {
            Text(
                text = stringResource(R.string.upnp_showing_filtered, shown, count),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.stoppedEarly) NoteRow(stringResource(R.string.upnp_stopped_note))
        if (state.truncated) NoteRow(stringResource(R.string.upnp_truncated_note, UpnpLimits.MAX_DEVICES))
        // Copy and Share export the filtered list, so they are hidden when the filter leaves nothing.
        if (shown > 0) ResultActionsRow(copyText = visible.report, onShare = onShare)
    }
}

/** Filters the listed devices by name, maker, model, address or service. */
@Composable
internal fun UpnpSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ToolTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text(stringResource(R.string.upnp_search_label)) },
        placeholder = { Text(stringResource(R.string.upnp_search_placeholder)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}

/** The search hides every device: say so and offer one tap to clear it. */
@Composable
internal fun UpnpNoMatchCard(
    query: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(modifier = modifier.fillMaxWidth(), shape = AppShapes.large) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.SearchOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.upnp_no_match_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = stringResource(R.string.upnp_no_match_body, query.trim()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = hapticAction(onClear), modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.upnp_no_match_clear))
            }
        }
    }
}

/** Done with nothing heard: likely reasons, and one tap to scan again. */
@Composable
internal fun UpnpEmptyPanel(
    onScanAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(modifier = modifier.fillMaxWidth(), shape = AppShapes.large) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.SearchOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.upnp_empty_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(R.string.upnp_empty_body), style = MaterialTheme.typography.bodyMedium)
            listOf(
                R.string.upnp_empty_reason_isolation,
                R.string.upnp_empty_reason_vpn,
                R.string.upnp_empty_reason_disabled,
                R.string.upnp_empty_reason_asleep,
            ).forEach { reason -> NoteRow(stringResource(reason)) }
            ToolRetryButton(
                text = stringResource(R.string.upnp_scan_again),
                onClick = onScanAgain,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

/** Failure: plain-language reason and Retry, in the shared error card. */
@Composable
internal fun UpnpErrorPanel(
    failure: UpnpScanFailure?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToolErrorCard(
        title = stringResource(R.string.upnp_error_title),
        message = stringResource(failure.messageRes()),
        modifier = modifier,
    ) {
        ToolRetryButton(text = stringResource(R.string.upnp_retry), onClick = onRetry)
    }
}

@StringRes
private fun UpnpScanFailure?.messageRes(): Int =
    when (this) {
        UpnpScanFailure.PERMISSION_DENIED -> R.string.upnp_error_permission
        UpnpScanFailure.NO_LOCAL_NETWORK -> R.string.upnp_error_no_local_network
        UpnpScanFailure.NETWORK_FAILED -> R.string.upnp_error_network
        UpnpScanFailure.GENERAL, null -> R.string.upnp_error_general
    }

/** A neutral one-line note with a leading icon (info by default). */
@Composable
internal fun NoteRow(
    text: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit = {
        Icon(
            Icons.Default.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
    },
) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
        verticalAlignment = Alignment.Top,
    ) {
        icon()
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
