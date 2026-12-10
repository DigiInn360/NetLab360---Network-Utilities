package com.digiinn360.netlab.app.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.components.pressScale
import com.digiinn360.netlab.app.ui.components.rememberReducedMotion
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.MonoText

object HomeNetworkCardTestTags {
    const val CARD = "home_network_card"
    const val SCAN = "home_network_scan"
    const val PING_ROUTER = "home_network_ping_router"
}

private const val SHIMMER_MILLIS = 900
private const val SHIMMER_MIN_ALPHA = 0.3f
private const val SHIMMER_MAX_ALPHA = 0.8f
private const val ENTER_SCALE = 0.96f
private const val ENTER_OFFSET_PX = 12f

/**
 * "Your network": the connection this device is on, its address, router and subnet, with one tap
 * to scan the network or ping the router, so the user never has to look an address up and type it.
 * [compact] keeps everything on one row for short landscape windows.
 */
@Composable
fun HomeNetworkCard(
    state: HomeNetworkState,
    compact: Boolean,
    onScanNetwork: () -> Unit,
    onPingRouter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enter by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(AppMotion.DurationMedium, easing = AppMotion.EaseOut),
        label = "network-card-enter",
    )
    val colors = MaterialTheme.colorScheme

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = enter
                    if (!reducedMotion) {
                        val scale = ENTER_SCALE + (1f - ENTER_SCALE) * enter
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - enter) * ENTER_OFFSET_PX
                    }
                }.border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp))
                .testTag(HomeNetworkCardTestTags.CARD),
    ) {
        // The card changes layout only when loading ends or the kind of connection changes;
        // a new address inside the same layout updates in place.
        AnimatedContent(
            targetState = state,
            contentKey = { current ->
                when (current) {
                    HomeNetworkState.Loading -> "loading"
                    is HomeNetworkState.Ready -> if (current.summary.isMessageOnly) "message" else "details"
                }
            },
            transitionSpec = { fadeIn(AppMotion.enter()) togetherWith fadeOut(AppMotion.exit()) },
            label = "network-card-state",
        ) { current ->
            val padding = if (compact) Modifier.padding(horizontal = 14.dp, vertical = 8.dp) else Modifier.padding(14.dp)
            Box(modifier = padding) {
                when (current) {
                    HomeNetworkState.Loading -> {
                        NetworkShimmer(compact = compact, reducedMotion = reducedMotion)
                    }

                    is HomeNetworkState.Ready -> {
                        val summary = current.summary
                        when {
                            summary.isMessageOnly -> NetworkMessage(summary)
                            compact -> CompactNetworkRow(summary, onScanNetwork, onPingRouter)
                            else -> NetworkDetails(summary, onScanNetwork, onPingRouter)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkDetails(
    summary: HomeNetworkSummary,
    onScanNetwork: () -> Unit,
    onPingRouter: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NetworkHeading(summary)
        NetworkFacts(summary)
        NetworkActions(summary, onScanNetwork, onPingRouter)
    }
}

@Composable
private fun NetworkHeading(summary: HomeNetworkSummary) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ConnectionIcon(summary.kind, size = 38)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_network_title),
                style = MonoText.label,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(summary.kind.labelRes()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NetworkFacts(summary: HomeNetworkSummary) {
    val unknown = stringResource(R.string.home_network_unknown)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        NetworkFact(stringResource(R.string.home_network_device_ip), summary.localIp ?: unknown)
        NetworkFact(stringResource(R.string.home_network_gateway), summary.gatewayIp ?: unknown)
        NetworkFact(stringResource(R.string.home_network_subnet), summary.cidr ?: unknown)
    }
}

@Composable
private fun NetworkFact(
    label: String,
    value: String,
) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoText.body,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NetworkActions(
    summary: HomeNetworkSummary,
    onScanNetwork: () -> Unit,
    onPingRouter: (String) -> Unit,
) {
    if (!summary.canScanNetwork && !summary.canPingRouter) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (summary.canScanNetwork) {
            val interaction = remember { MutableInteractionSource() }
            FilledTonalButton(
                onClick = hapticAction(onScanNetwork),
                interactionSource = interaction,
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .pressScale(interaction)
                        .testTag(HomeNetworkCardTestTags.SCAN),
            ) {
                Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.home_network_scan))
            }
        }
        summary.gatewayIp?.takeIf { summary.canPingRouter }?.let { gateway ->
            val interaction = remember { MutableInteractionSource() }
            OutlinedButton(
                onClick = hapticAction { onPingRouter(gateway) },
                interactionSource = interaction,
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .pressScale(interaction)
                        .testTag(HomeNetworkCardTestTags.PING_ROUTER),
            ) {
                Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.home_network_ping_router))
            }
        }
    }
}

/** One row for short landscape windows: connection, this device's address, and the two actions. */
@Composable
private fun CompactNetworkRow(
    summary: HomeNetworkSummary,
    onScanNetwork: () -> Unit,
    onPingRouter: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ConnectionIcon(summary.kind, size = 28)
        Text(
            text = stringResource(summary.kind.labelRes()),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        val unknown = stringResource(R.string.home_network_unknown)
        Text(
            text =
                stringResource(
                    R.string.home_network_compact_address,
                    summary.localIp ?: unknown,
                    summary.cidr ?: unknown,
                ),
            style = MonoText.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (summary.canScanNetwork) {
            CompactAction(
                label = stringResource(R.string.home_network_scan),
                icon = Icons.Default.Devices,
                testTag = HomeNetworkCardTestTags.SCAN,
                onClick = onScanNetwork,
            )
        }
        summary.gatewayIp?.takeIf { summary.canPingRouter }?.let { gateway ->
            CompactAction(
                label = stringResource(R.string.home_network_ping_router),
                icon = Icons.Default.NetworkCheck,
                testTag = HomeNetworkCardTestTags.PING_ROUTER,
                onClick = { onPingRouter(gateway) },
            )
        }
    }
}

@Composable
private fun CompactAction(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    TextButton(
        onClick = hapticAction(onClick),
        interactionSource = interaction,
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .pressScale(interaction)
                .testTag(testTag),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(label, maxLines = 1)
    }
}

/** Offline or mobile data: a short line, no addresses and no scan. */
@Composable
private fun NetworkMessage(summary: HomeNetworkSummary) {
    val message =
        if (summary.kind == HomeConnectionKind.OFFLINE) {
            R.string.home_network_offline_message
        } else {
            R.string.home_network_mobile_message
        }
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ConnectionIcon(summary.kind, size = 28)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(summary.kind.labelRes()),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConnectionIcon(
    kind: HomeConnectionKind,
    size: Int,
) {
    val colors = MaterialTheme.colorScheme
    val offline = kind == HomeConnectionKind.OFFLINE
    Box(
        modifier =
            Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (offline) colors.errorContainer else colors.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = kind.icon(),
            contentDescription = null,
            tint = if (offline) colors.onErrorContainer else colors.onPrimaryContainer,
            modifier = Modifier.size((size * 0.55f).dp),
        )
    }
}

/** Pulsing placeholder lines while the link is read; they hold still with reduced motion. */
@Composable
private fun NetworkShimmer(
    compact: Boolean,
    reducedMotion: Boolean,
) {
    val description = stringResource(R.string.home_network_loading)
    val transition = rememberInfiniteTransition(label = "network-card-shimmer")
    val pulse by transition.animateFloat(
        initialValue = SHIMMER_MIN_ALPHA,
        targetValue = SHIMMER_MAX_ALPHA,
        animationSpec = infiniteRepeatable(tween(SHIMMER_MILLIS, easing = AppMotion.EaseInOut), RepeatMode.Reverse),
        label = "network-card-shimmer-alpha",
    )
    val alpha = if (reducedMotion) SHIMMER_MIN_ALPHA else pulse
    val placeholder = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
    val lineShape = RoundedCornerShape(6.dp)
    Column(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(if (compact) 28.dp else 38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(placeholder),
            )
            Box(
                Modifier
                    .widthIn(max = 180.dp)
                    .fillMaxWidth(0.5f)
                    .height(14.dp)
                    .clip(lineShape)
                    .background(placeholder),
            )
        }
        if (!compact) {
            Box(
                Modifier
                    .fillMaxWidth(0.8f)
                    .height(14.dp)
                    .clip(lineShape)
                    .background(placeholder),
            )
            Box(
                Modifier
                    .widthIn(max = 200.dp)
                    .fillMaxWidth(0.6f)
                    .height(36.dp)
                    .clip(lineShape)
                    .background(placeholder),
            )
        }
    }
}

private fun HomeConnectionKind.labelRes(): Int =
    when (this) {
        HomeConnectionKind.WIFI -> R.string.home_network_wifi
        HomeConnectionKind.ETHERNET -> R.string.home_network_ethernet
        HomeConnectionKind.MOBILE_DATA -> R.string.home_network_mobile
        HomeConnectionKind.VPN -> R.string.home_network_vpn
        HomeConnectionKind.OTHER -> R.string.home_network_other
        HomeConnectionKind.OFFLINE -> R.string.home_network_offline
    }

private fun HomeConnectionKind.icon(): ImageVector =
    when (this) {
        HomeConnectionKind.WIFI -> Icons.Default.Wifi
        HomeConnectionKind.ETHERNET -> Icons.Default.SettingsEthernet
        HomeConnectionKind.MOBILE_DATA -> Icons.Default.SignalCellularAlt
        HomeConnectionKind.VPN -> Icons.Default.VpnLock
        HomeConnectionKind.OTHER -> Icons.Default.Lan
        HomeConnectionKind.OFFLINE -> Icons.Default.WifiOff
    }
