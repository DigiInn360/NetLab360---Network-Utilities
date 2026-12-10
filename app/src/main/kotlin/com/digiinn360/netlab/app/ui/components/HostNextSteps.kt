package com.digiinn360.netlab.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.navigation.HostTool
import com.digiinn360.netlab.app.ui.navigation.NavRoutes
import com.digiinn360.netlab.app.ui.navigation.ToolDestination
import com.digiinn360.netlab.app.ui.navigation.ToolHost
import com.digiinn360.netlab.app.ui.navigation.ToolIntent
import com.digiinn360.netlab.app.ui.navigation.ToolPort
import com.digiinn360.netlab.app.ui.navigation.ToolSource

/**
 * Opens a tool route as a handoff. Provided once around the nav host so any result card can
 * hand a host on without threading a callback through every screen. The default does nothing
 * (previews and tests).
 */
val LocalToolNavigator = staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * Which follow-up tools a host can be handed to. [WATCH] opens Watcher's add form pre-filled; it is
 * opt-in, never part of the default steps.
 */
enum class NextStep { PING, PORTS, HTTP, TLS, WATCH }

/** Builds the route for [step] with [host], or null when the host cannot be carried. Pure. */
internal fun nextStepRoute(
    step: NextStep,
    host: String,
    source: ToolSource,
): String? {
    val toolHost = ToolHost.parse(host) ?: return null
    return when (step) {
        NextStep.PING -> {
            NavRoutes.Ping.createRoute(ToolIntent(ToolDestination.HostTarget(HostTool.PING, toolHost), source))
        }

        NextStep.PORTS -> {
            NavRoutes.Ports.createRoute(ToolIntent(ToolDestination.HostTarget(HostTool.PORTS, toolHost), source))
        }

        NextStep.HTTP -> {
            NavRoutes.HttpProbe.createRoute(
                ToolIntent(ToolDestination.HostTarget(HostTool.HTTP, toolHost, ToolPort.parse(443)), source),
            )
        }

        NextStep.TLS -> {
            NavRoutes.TlsInspector.createRoute(
                ToolIntent(ToolDestination.HostTarget(HostTool.TLS, toolHost, ToolPort.parse(443)), source),
            )
        }

        NextStep.WATCH -> {
            NavRoutes.Watcher.createRoute(ToolIntent(ToolDestination.HostTarget(HostTool.WATCHER, toolHost), source))
        }
    }
}

/**
 * "Next step" row: hands [host] to another tool in one tap, so the user never retypes it.
 * Chips the host cannot be carried to are left out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HostNextStepsRow(
    host: String,
    source: ToolSource,
    modifier: Modifier = Modifier,
    steps: List<NextStep> = listOf(NextStep.PORTS, NextStep.HTTP, NextStep.TLS),
    onNavigate: (String) -> Unit = LocalToolNavigator.current,
) {
    val routes = steps.mapNotNull { step -> nextStepRoute(step, host, source)?.let { step to it } }
    if (routes.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.next_steps_title),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            routes.forEach { (step, route) ->
                AssistChip(
                    onClick = hapticAction { onNavigate(route) },
                    label = { Text(stringResource(step.labelRes())) },
                    leadingIcon = {
                        Icon(step.icon(), contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

private fun NextStep.labelRes(): Int =
    when (this) {
        NextStep.PING -> R.string.next_step_ping
        NextStep.PORTS -> R.string.next_step_ports
        NextStep.HTTP -> R.string.next_step_http
        NextStep.TLS -> R.string.next_step_tls
        NextStep.WATCH -> R.string.watcher_next_step_watch
    }

private fun NextStep.icon() =
    when (this) {
        NextStep.PING -> Icons.Default.NetworkCheck
        NextStep.PORTS -> Icons.Default.SettingsEthernet
        NextStep.HTTP -> Icons.Default.Http
        NextStep.TLS -> Icons.Default.Lock
        NextStep.WATCH -> Icons.Default.Visibility
    }
