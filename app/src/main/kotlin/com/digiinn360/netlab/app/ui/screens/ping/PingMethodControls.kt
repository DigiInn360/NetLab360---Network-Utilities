package com.digiinn360.netlab.app.ui.screens.ping

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.AppModalBottomSheet
import com.digiinn360.netlab.app.ui.components.ToolTextField
import com.digiinn360.netlab.app.ui.components.rememberReducedMotion
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.MonoFamily
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.core.network.ping.PingMethod

// Test tags for the method controls.
internal const val PING_METHOD_ROW_TAG = "ping_method_row"
internal const val PING_METHOD_HINT_TAG = "ping_method_hint"
internal const val PING_PORT_FIELD_TAG = "ping_port_field"
internal const val PING_HTTP_STATUS_TAG = "ping_http_status"

internal fun pingMethodSegmentTag(method: PingMethod): String = "ping_method_${method.name.lowercase()}"

internal const val PING_METHOD_GUIDE_TAG = "ping_method_guide"
internal const val PING_METHOD_GUIDE_SHEET_TAG = "ping_method_guide_sheet"
internal const val PING_PORT_PRESETS_TAG = "ping_port_presets"

internal fun pingPortPresetTag(port: Int): String = "ping_port_preset_$port"

private val MIN_TOUCH_TARGET = 48.dp
private val GUIDE_METHOD_COLUMN = 40.dp

/** A common port offered as a one-tap chip under the TCP port field. */
internal data class PingPortPreset(
    val port: Int,
    @StringRes val captionRes: Int,
)

@Suppress("MagicNumber")
internal val PING_PORT_PRESETS =
    listOf(
        PingPortPreset(80, R.string.ping_method_port_caption_http),
        PingPortPreset(443, R.string.ping_method_port_caption_https),
        PingPortPreset(22, R.string.ping_method_port_caption_ssh),
        PingPortPreset(53, R.string.ping_method_port_caption_dns),
    )

/**
 * ICMP / TCP / HTTP choice with a one-line hint for the selected method. The trigger itself does
 * not animate (DESIGN.md: repeated actions do not animate their trigger); only the hint crossfades.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
internal fun PingMethodSelector(
    method: PingMethod,
    enabled: Boolean,
    onMethodChange: (PingMethod) -> Unit,
) {
    val methods = PingMethod.entries
    var showGuide by rememberSaveable { mutableStateOf(false) }
    val selectedState = stringResource(R.string.ping_method_state_selected)
    val notSelectedState = stringResource(R.string.ping_method_state_not_selected)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.ping_method_label),
            style = MonoText.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth().testTag(PING_METHOD_ROW_TAG),
        ) {
            methods.forEachIndexed { index, option ->
                val selected = option == method
                SegmentedButton(
                    selected = selected,
                    onClick = { if (!selected) onMethodChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = methods.size),
                    enabled = enabled,
                    modifier =
                        Modifier
                            .heightIn(min = MIN_TOUCH_TARGET)
                            .testTag(pingMethodSegmentTag(option))
                            .semantics { stateDescription = if (selected) selectedState else notSelectedState },
                    label = { Text(stringResource(option.labelRes()), style = MonoText.figure) },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = method,
                transitionSpec = { fadeIn(AppMotion.effect()) togetherWith fadeOut(AppMotion.exit()) },
                label = "ping_method_hint",
                modifier = Modifier.weight(1f),
            ) { shown ->
                Text(
                    text = stringResource(shown.hintRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().testTag(PING_METHOD_HINT_TAG),
                )
            }
            TextButton(
                onClick = { showGuide = true },
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).testTag(PING_METHOD_GUIDE_TAG),
            ) {
                Text(stringResource(R.string.ping_method_which_action), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    if (showGuide) {
        PingMethodGuideSheet(onDismiss = { showGuide = false })
    }
}

/** Short "which method?" guide: one row per kind of target, each naming the method to use. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
private fun PingMethodGuideSheet(onDismiss: () -> Unit) {
    val rows =
        listOf(
            Triple(PingMethod.ICMP, R.string.ping_method_which_icmp_case, R.string.ping_method_which_icmp_answer),
            Triple(PingMethod.TCP, R.string.ping_method_which_tcp_case, R.string.ping_method_which_tcp_answer),
            Triple(PingMethod.HTTP, R.string.ping_method_which_http_case, R.string.ping_method_which_http_answer),
        )
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
                    .testTag(PING_METHOD_GUIDE_SHEET_TAG),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.ping_method_which_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            rows.forEach { (option, case, answer) ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp).semantics(mergeDescendants = true) {},
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(option.labelRes()),
                            style = MonoText.label,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(GUIDE_METHOD_COLUMN),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(case),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(answer),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The TCP port field, shown for [PingMethod.TCP] only. It expands in with the "lock on" ease-out;
 * with reduced motion it only fades.
 */
@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
internal fun PingPortField(
    visible: Boolean,
    portText: String,
    enabled: Boolean,
    onPortChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter =
            if (reducedMotion) {
                fadeIn(AppMotion.effect())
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
        val invalid = pingPortInvalid(portText)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolTextField(
                value = portText,
                onValueChange = onPortChange,
                label = { Text(stringResource(R.string.ping_method_port_label)) },
                placeholder = { Text(stringResource(R.string.ping_method_port_placeholder), fontFamily = MonoFamily) },
                leadingIcon = { Icon(Icons.Default.SettingsEthernet, contentDescription = null) },
                isError = invalid,
                supportingText =
                    if (invalid) {
                        { Text(stringResource(R.string.ping_method_port_invalid)) }
                    } else {
                        null
                    },
                singleLine = true,
                textStyle = LocalTextStyle.current.merge(TextStyle(fontFamily = MonoFamily)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onDone() }),
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().testTag(PING_PORT_FIELD_TAG),
            )
            PingPortPresets(portText = portText, enabled = enabled, onPortChange = onPortChange)
        }
    }
}

/** Common ports with a tiny service caption; the chip equal to the field is the selected one. */
@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
private fun PingPortPresets(
    portText: String,
    enabled: Boolean,
    onPortChange: (String) -> Unit,
) {
    val selectedState = stringResource(R.string.ping_method_state_selected)
    val notSelectedState = stringResource(R.string.ping_method_state_not_selected)
    Row(
        modifier = Modifier.fillMaxWidth().testTag(PING_PORT_PRESETS_TAG),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PING_PORT_PRESETS.forEach { preset ->
            val selected = portText == preset.port.toString()
            val caption = stringResource(preset.captionRes)
            val description = stringResource(R.string.ping_method_port_chip_cd, preset.port, caption)
            FilterChip(
                selected = selected,
                onClick = { if (!selected) onPortChange(preset.port.toString()) },
                enabled = enabled,
                label = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        Text(text = preset.port.toString(), style = MonoText.label)
                        Text(text = caption, style = MaterialTheme.typography.labelSmall)
                    }
                },
                modifier =
                    Modifier
                        .heightIn(min = MIN_TOUCH_TARGET)
                        .testTag(pingPortPresetTag(preset.port))
                        .semantics {
                            contentDescription = description
                            stateDescription = if (selected) selectedState else notSelectedState
                        },
            )
        }
    }
}

/**
 * HTTP status of one reply: the code in mono with a short phrase ("200 OK", "404 Not found").
 * 2xx reads as healthy (tertiary), 1xx and 3xx as neutral (primary), 4xx and 5xx as errors.
 */
@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
internal fun PingHttpStatusBadge(
    code: Int,
    modifier: Modifier = Modifier,
) {
    val color =
        when (httpStatusTone(code)) {
            PingHttpStatusTone.HEALTHY -> MaterialTheme.colorScheme.tertiary
            PingHttpStatusTone.NEUTRAL -> MaterialTheme.colorScheme.primary
            PingHttpStatusTone.ERROR -> MaterialTheme.colorScheme.error
        }
    val phrase = stringResource(httpStatusPhraseRes(code))
    val description = stringResource(R.string.ping_method_http_status_cd, code, phrase)
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(percent = 50),
        modifier =
            modifier
                .testTag(PING_HTTP_STATUS_TAG)
                .clearAndSetSemantics { contentDescription = description },
    ) {
        Text(
            text = stringResource(R.string.ping_method_http_status_badge, code, phrase),
            style = MonoText.label,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
