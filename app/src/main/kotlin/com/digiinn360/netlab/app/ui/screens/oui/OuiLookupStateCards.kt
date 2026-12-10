package com.digiinn360.netlab.app.ui.screens.oui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.ToolRetryButton
import com.digiinn360.netlab.app.ui.theme.AppShapes

private const val CARD_PADDING_DP = 16
private const val LOADING_PADDING_DP = 24
private const val STATE_GAP_DP = 8

@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@OptIn(ExperimentalLayoutApi::class)
internal fun OuiIdleCard(onExample: (String) -> Unit = {}) {
    ElevatedCard(shape = AppShapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(CARD_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(STATE_GAP_DP.dp),
        ) {
            Text(
                text = stringResource(R.string.oui_idle_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.oui_idle_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.oui_examples_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    R.string.oui_example_vendor_label to "B8:27:EB:12:34:56",
                    R.string.oui_example_private_label to "02:11:22:33:44:55",
                    R.string.oui_example_prefix_label to "00:1A:11",
                ).forEach { (label, mac) ->
                    SuggestionChip(
                        onClick = { onExample(mac) },
                        label = { Text(stringResource(label)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
internal fun OuiLoadingCard() {
    Box(modifier = Modifier.fillMaxWidth().padding(LOADING_PADDING_DP.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.oui_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
internal fun OuiFailedCard(
    reason: OuiLookupFailure,
    onRetry: () -> Unit,
) {
    val clipboard = reason == OuiLookupFailure.CLIPBOARD_EMPTY
    val title =
        stringResource(if (clipboard) R.string.oui_failed_clipboard_title else R.string.oui_failed_no_valid_title)
    val body =
        stringResource(if (clipboard) R.string.oui_failed_clipboard_body else R.string.oui_failed_no_valid_body)
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = AppShapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(CARD_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(STATE_GAP_DP.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            ToolRetryButton(text = stringResource(R.string.oui_retry), onClick = onRetry)
        }
    }
}
