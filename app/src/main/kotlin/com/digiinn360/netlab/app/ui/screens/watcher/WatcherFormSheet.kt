@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.digiinn360.netlab.app.ui.screens.watcher

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.AppModalBottomSheet
import com.digiinn360.netlab.app.ui.components.ToolTextField
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.AppShapes
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.core.domain.WatchDraftProblem
import com.digiinn360.netlab.core.domain.WatchTargetDraft
import com.digiinn360.netlab.core.network.watcher.WatchInterval
import com.digiinn360.netlab.core.network.watcher.WatchMethod

private const val MAX_PORT_DIGITS = 5
private const val MAX_STATUS_DIGITS = 3

/**
 * Add / edit sheet for one watched target. [presets] are offered as one-tap fills when adding;
 * [onPreset] receives the preset and its resolved name.
 */
@Composable
internal fun WatcherFormSheet(
    form: WatcherFormState,
    onEdit: ((WatchTargetDraft) -> WatchTargetDraft) -> Unit,
    onMethodChange: (WatchMethod) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    presets: List<WatcherPreset> = emptyList(),
    onPreset: (WatcherPreset, String) -> Unit = { _, _ -> },
) {
    val draft = form.draft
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
            val titleRes =
                if (form.editingId == null) R.string.watcher_form_add_title else R.string.watcher_form_edit_title
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (form.editingId == null && presets.isNotEmpty()) {
                PresetRow(presets = presets, onPreset = onPreset)
            }
            ToolTextField(
                value = draft.name,
                onValueChange = { value -> onEdit { it.copy(name = value) } },
                label = { Text(stringResource(R.string.watcher_form_name_label)) },
                placeholder = { Text(stringResource(R.string.watcher_form_name_placeholder)) },
                leadingIcon = { FieldIcon(Icons.Default.Badge) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.medium,
            )
            MethodSelector(selected = draft.method, onSelect = onMethodChange)
            AnimatedContent(
                targetState = draft.method,
                transitionSpec = { fadeIn(AppMotion.enter()) togetherWith fadeOut(AppMotion.exit()) },
                label = "watcher-form-method",
            ) { method ->
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.s + AppSpacing.xs)) {
                    when (method) {
                        WatchMethod.ICMP -> {
                            HostField(form, onEdit)
                        }

                        WatchMethod.TCP -> {
                            HostField(form, onEdit)
                            PortField(form, onEdit)
                        }

                        WatchMethod.HTTP -> {
                            HttpFields(form, onEdit)
                        }
                    }
                }
            }
            IntervalSelector(
                selected = draft.interval,
                onSelect = { interval -> onEdit { it.copy(interval = interval) } },
            )
            AnimatedVisibility(visible = draft.interval.foregroundOnly) {
                Text(
                    text = stringResource(R.string.watcher_form_interval_background_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            EnabledRow(enabled = draft.enabled, onChange = { value -> onEdit { it.copy(enabled = value) } })
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s, Alignment.End),
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
                    Text(stringResource(R.string.watcher_form_cancel))
                }
                Button(
                    onClick = hapticAction(onSave),
                    modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                ) {
                    Text(stringResource(R.string.watcher_form_save))
                }
            }
        }
    }
}

/** One-tap starting targets: fill name, method and address, then the user can still edit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetRow(
    presets: List<WatcherPreset>,
    onPreset: (WatcherPreset, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Text(
            text = stringResource(R.string.watcher_form_presets_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            presets.forEach { preset ->
                val name = stringResource(preset.nameRes)
                AssistChip(
                    onClick = hapticAction { onPreset(preset, name) },
                    label = { Text(name) },
                    leadingIcon = {
                        Icon(
                            imageVector = preset.icon(),
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                    modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                )
            }
        }
    }
}

private fun WatcherPreset.icon(): ImageVector =
    when {
        nameRes == R.string.watcher_preset_router -> Icons.Default.Router
        method == WatchMethod.HTTP -> Icons.Default.Language
        else -> Icons.Default.Dns
    }

@Composable
private fun FieldIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MethodSelector(
    selected: WatchMethod,
    onSelect: (WatchMethod) -> Unit,
) {
    val methods = WatchMethod.entries
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Text(
            text = stringResource(R.string.watcher_form_method_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            methods.forEachIndexed { index, method ->
                SegmentedButton(
                    selected = selected == method,
                    onClick = { onSelect(method) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = methods.size),
                    modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                    label = { Text(stringResource(method.labelRes()), maxLines = 1) },
                )
            }
        }
    }
}

@Composable
private fun HostField(
    form: WatcherFormState,
    onEdit: ((WatchTargetDraft) -> WatchTargetDraft) -> Unit,
) {
    val problem =
        form.visibleProblem(WatchDraftProblem.HOST_BLANK) ?: form.visibleProblem(WatchDraftProblem.HOST_INVALID)
    ToolTextField(
        value = form.draft.host,
        onValueChange = { value -> onEdit { it.copy(host = value) } },
        label = { Text(stringResource(R.string.watcher_form_host_label)) },
        placeholder = { Text(stringResource(R.string.watcher_form_host_placeholder), style = MonoText.body) },
        leadingIcon = { FieldIcon(Icons.Default.Dns) },
        isError = problem != null,
        supportingText =
            if (problem != null) {
                { Text(stringResource(problem.messageRes())) }
            } else {
                null
            },
        singleLine = true,
        textStyle = MonoText.figure,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.medium,
    )
}

@Composable
private fun PortField(
    form: WatcherFormState,
    onEdit: ((WatchTargetDraft) -> WatchTargetDraft) -> Unit,
) {
    val problem = form.visibleProblem(WatchDraftProblem.PORT_INVALID)
    ToolTextField(
        value = form.draft.port,
        onValueChange = { value ->
            val digits = value.filter(Char::isDigit).take(MAX_PORT_DIGITS)
            onEdit { it.copy(port = digits) }
        },
        label = { Text(stringResource(R.string.watcher_form_port_label)) },
        leadingIcon = { FieldIcon(Icons.Default.Numbers) },
        isError = problem != null,
        supportingText =
            if (problem != null) {
                { Text(stringResource(problem.messageRes())) }
            } else {
                null
            },
        singleLine = true,
        textStyle = MonoText.figure,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.medium,
    )
}

@Composable
private fun HttpFields(
    form: WatcherFormState,
    onEdit: ((WatchTargetDraft) -> WatchTargetDraft) -> Unit,
) {
    val draft = form.draft
    val urlProblem =
        form.visibleProblem(WatchDraftProblem.URL_BLANK) ?: form.visibleProblem(WatchDraftProblem.URL_INVALID)
    ToolTextField(
        value = draft.url,
        onValueChange = { value -> onEdit { it.copy(url = value) } },
        label = { Text(stringResource(R.string.watcher_form_url_label)) },
        placeholder = { Text(stringResource(R.string.watcher_form_url_placeholder), style = MonoText.body) },
        leadingIcon = { FieldIcon(Icons.Default.Link) },
        isError = urlProblem != null,
        supportingText = { Text(stringResource(urlProblem?.messageRes() ?: R.string.watcher_form_url_hint)) },
        singleLine = true,
        textStyle = MonoText.figure,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.medium,
    )
    val statusProblem = form.visibleProblem(WatchDraftProblem.STATUS_RANGE_INVALID)
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.s)) {
        StatusField(
            value = draft.statusMin,
            label = stringResource(R.string.watcher_form_status_min_label),
            isError = statusProblem != null,
            onValue = { value -> onEdit { it.copy(statusMin = value) } },
            modifier = Modifier.weight(1f),
        )
        StatusField(
            value = draft.statusMax,
            label = stringResource(R.string.watcher_form_status_max_label),
            isError = statusProblem != null,
            onValue = { value -> onEdit { it.copy(statusMax = value) } },
            modifier = Modifier.weight(1f),
        )
    }
    Text(
        text = stringResource(statusProblem?.messageRes() ?: R.string.watcher_form_status_hint),
        style = MaterialTheme.typography.bodySmall,
        color = if (statusProblem != null) colors.error else colors.onSurfaceVariant,
        modifier = Modifier.padding(start = AppSpacing.m),
    )
    ToolTextField(
        value = draft.bodyContains,
        onValueChange = { value -> onEdit { it.copy(bodyContains = value) } },
        label = { Text(stringResource(R.string.watcher_form_body_label)) },
        leadingIcon = { FieldIcon(Icons.Default.FindInPage) },
        supportingText = { Text(stringResource(R.string.watcher_form_body_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.medium,
    )
}

@Composable
private fun StatusField(
    value: String,
    label: String,
    isError: Boolean,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ToolTextField(
        value = value,
        onValueChange = { onValue(it.filter(Char::isDigit).take(MAX_STATUS_DIGITS)) },
        label = { Text(label) },
        isError = isError,
        singleLine = true,
        showClear = false,
        textStyle = MonoText.figure,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier,
        shape = AppShapes.medium,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntervalSelector(
    selected: WatchInterval,
    onSelect: (WatchInterval) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Text(
            text = stringResource(R.string.watcher_form_interval_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.s)) {
            WatchInterval.entries.forEach { interval ->
                val intervalLabel = stringResource(interval.labelRes())
                FilterChip(
                    selected = interval == selected,
                    onClick = { onSelect(interval) },
                    label = {
                        Text(
                            text =
                                if (interval.foregroundOnly) {
                                    stringResource(R.string.watcher_interval_screen_only, intervalLabel)
                                } else {
                                    intervalLabel
                                },
                            style = MonoText.label,
                        )
                    },
                    modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                )
            }
        }
    }
}

@Composable
private fun EnabledRow(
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
