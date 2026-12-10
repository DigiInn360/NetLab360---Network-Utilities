package com.digiinn360.netlab.app.ui.screens.watcher

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.pressScale
import com.digiinn360.netlab.app.ui.components.rememberReducedMotion
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.AppShapes
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.core.network.watcher.WatchCheck
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchState
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatcherMath
import java.util.Locale

/** DESIGN.md: one radius rule, 14dp cards. */
internal val WatcherCardShape = RoundedCornerShape(14.dp)

internal val WatcherMinTouchTarget: Dp = 48.dp

/** What a target's status dot and label show. Paused beats checking beats the last result. */
internal enum class WatchDisplayState { UP, DOWN, UNKNOWN, CHECKING, PAUSED }

internal fun displayStateOf(
    target: WatchTarget,
    checking: Boolean,
): WatchDisplayState =
    when {
        !target.enabled && !checking -> {
            WatchDisplayState.PAUSED
        }

        checking -> {
            WatchDisplayState.CHECKING
        }

        else -> {
            when (WatcherMath.stateOf(target.history)) {
                WatchState.UP -> WatchDisplayState.UP
                WatchState.DOWN -> WatchDisplayState.DOWN
                WatchState.UNKNOWN -> WatchDisplayState.UNKNOWN
            }
        }
    }

@StringRes
internal fun WatchDisplayState.labelRes(): Int =
    when (this) {
        WatchDisplayState.UP -> R.string.watcher_state_up
        WatchDisplayState.DOWN -> R.string.watcher_state_down
        WatchDisplayState.UNKNOWN -> R.string.watcher_state_unknown
        WatchDisplayState.CHECKING -> R.string.watcher_state_checking
        WatchDisplayState.PAUSED -> R.string.watcher_state_paused
    }

/** Uptime with one decimal below 100%, e.g. "99.2". Locale-stable so mono digits line up. */
internal fun formatUptime(percent: Double): String = if (percent >= FULL_PERCENT) "100" else String.format(Locale.US, "%.1f", percent)

private const val FULL_PERCENT = 100.0

/**
 * Status dot: teal when up, error red when down, outline when unknown or paused. While a check
 * runs, a ring pulses out from the dot; with reduced motion the ring holds still.
 */
@Composable
internal fun WatchStatusDot(
    state: WatchDisplayState,
    modifier: Modifier = Modifier,
    dotSize: Dp = 12.dp,
) {
    val colors = MaterialTheme.colorScheme
    val target =
        when (state) {
            WatchDisplayState.UP -> colors.tertiary
            WatchDisplayState.DOWN -> colors.error
            WatchDisplayState.CHECKING -> colors.primary
            WatchDisplayState.UNKNOWN, WatchDisplayState.PAUSED -> colors.outline
        }
    val color by animateColorAsState(target, AppMotion.effect(), label = "watcher-dot-color")
    val reducedMotion = rememberReducedMotion()
    val pulse =
        if (state == WatchDisplayState.CHECKING && !reducedMotion) {
            val transition = rememberInfiniteTransition(label = "watcher-dot-pulse")
            val progress by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = AppMotion.EaseOut), RepeatMode.Restart),
                label = "watcher-dot-pulse-progress",
            )
            progress
        } else {
            null
        }
    Canvas(modifier = modifier.size(dotSize * 2)) {
        val radius = dotSize.toPx() / 2f
        if (state == WatchDisplayState.CHECKING) {
            val ringProgress = pulse ?: STATIC_RING_PROGRESS
            drawCircle(
                color = color.copy(alpha = (1f - ringProgress) * RING_MAX_ALPHA),
                radius = radius * (1f + ringProgress),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        if (state == WatchDisplayState.PAUSED || state == WatchDisplayState.UNKNOWN) {
            drawCircle(color = color, radius = radius - 1.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
        } else {
            drawCircle(color = color, radius = radius)
        }
    }
}

private const val PULSE_MILLIS = 1_200
private const val STATIC_RING_PROGRESS = 0.4f
private const val RING_MAX_ALPHA = 0.6f

/**
 * Tiny latency sparkline of the recent checks, in tertiary. Failed checks sit on the baseline
 * as error ticks so an outage reads as a gap with red marks under it.
 */
@Composable
internal fun LatencySparkline(
    history: List<WatchCheck>,
    modifier: Modifier = Modifier,
) {
    val line = MaterialTheme.colorScheme.tertiary
    val fail = MaterialTheme.colorScheme.error
    val base = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier.clearAndSetSemantics { }) {
        val strokePx = 1.5.dp.toPx()
        val baseline = size.height - strokePx / 2
        drawLine(base, Offset(0f, baseline), Offset(size.width, baseline), strokePx / 2)
        if (history.isEmpty()) return@Canvas
        val latencies = history.mapNotNull { if (it.up) it.latencyMs else null }
        val max = (latencies.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val min = (latencies.minOrNull() ?: 0L).toFloat()
        val span = (max - min).coerceAtLeast(1f)
        val step = if (history.size > 1) size.width / (history.size - 1) else 0f
        val usable = size.height - strokePx * 2
        val path = Path()
        var penDown = false
        history.forEachIndexed { index, check ->
            val x = if (history.size > 1) index * step else size.width / 2f
            val latency = check.latencyMs
            if (check.up && latency != null) {
                val y = strokePx + usable * (1f - (latency - min) / span)
                if (penDown) path.lineTo(x, y) else path.moveTo(x, y)
                penDown = true
            } else {
                penDown = false
                if (!check.up) {
                    drawLine(fail, Offset(x, size.height), Offset(x, size.height - FAIL_TICK_DP.dp.toPx()), strokePx)
                }
            }
        }
        drawPath(path, line, style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private const val FAIL_TICK_DP = 6

/** Non-interactive pill naming the check method, e.g. "TCP 22". */
@Composable
internal fun WatchMethodChip(
    target: WatchTarget,
    modifier: Modifier = Modifier,
) {
    val label =
        when (target.method) {
            WatchMethod.TCP -> stringResource(R.string.watcher_method_tcp_chip, target.port)
            else -> stringResource(target.method.labelRes())
        }
    Surface(
        modifier = modifier,
        shape = AppShapes.pill,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Text(
            text = label,
            style = MonoText.label,
            modifier = Modifier.padding(horizontal = AppSpacing.s + AppSpacing.xs, vertical = AppSpacing.xs),
        )
    }
}

/** One watched target in the list. Tapping opens its detail sheet. */
@Composable
internal fun WatcherTargetCard(
    target: WatchTarget,
    checking: Boolean,
    nowMillis: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalContext.current.resources
    val display = displayStateOf(target, checking)
    val stateLabel = stringResource(display.labelRes())
    val last = target.lastCheck
    val lastText =
        if (last != null) {
            stringResource(R.string.watcher_last_checked, relativeTimeText(resources, last.timestampMillis, nowMillis))
        } else {
            stringResource(R.string.watcher_never_checked)
        }
    val intervalText = stringResource(R.string.watcher_every_interval, stringResource(target.interval.labelRes()))
    val lastLatency = last?.latencyMs?.takeIf { last.up }
    val latencyText =
        if (lastLatency != null) {
            stringResource(R.string.watcher_latency_ms, lastLatency.toInt())
        } else {
            stringResource(R.string.watcher_latency_none)
        }
    val uptime = WatcherMath.uptimePercent(target.history)
    val uptimeText =
        if (uptime != null) {
            stringResource(R.string.watcher_uptime, formatUptime(uptime))
        } else {
            stringResource(R.string.watcher_uptime_none)
        }
    val failureLine =
        if (last != null && !last.up && display == WatchDisplayState.DOWN) failureText(resources, last) else null
    val separator = stringResource(R.string.watcher_summary_separator)
    val latencyColor =
        if (display == WatchDisplayState.DOWN) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val interaction = remember { MutableInteractionSource() }
    val openDetailsLabel = stringResource(R.string.watcher_card_open_details)
    val openDetails = onClick

    ElevatedCard(
        onClick = onClick,
        interactionSource = interaction,
        shape = WatcherCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier =
            modifier
                .fillMaxWidth()
                .pressScale(interaction)
                .semantics(mergeDescendants = true) {
                    stateDescription = stateLabel
                    // Names the action for TalkBack ("double-tap to open details").
                    this.onClick(label = openDetailsLabel) {
                        openDetails()
                        true
                    }
                },
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WatchStatusDot(display)
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(horizontal = AppSpacing.s),
                ) {
                    Text(
                        text = target.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (target.name.isNotBlank()) {
                        Text(
                            text = target.host,
                            style = MonoText.body,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                WatchMethodChip(target)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.m),
            ) {
                Text(
                    text = latencyText,
                    style = MonoText.figure,
                    color = latencyColor,
                )
                Text(
                    text = uptimeText,
                    style = MonoText.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                LatencySparkline(
                    history = target.history,
                    modifier =
                        Modifier
                            .width(SPARKLINE_WIDTH_DP.dp)
                            .height(SPARKLINE_HEIGHT_DP.dp),
                )
            }
            if (failureLine != null) {
                Text(
                    text = failureLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (display == WatchDisplayState.UNKNOWN) {
                Text(
                    text = stringResource(R.string.watcher_unchecked_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = listOf(stateLabel, lastText, intervalText).joinToString(separator),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Announces "Up" / "Down" / "Checking" as checks land.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

private const val SPARKLINE_WIDTH_DP = 84
private const val SPARKLINE_HEIGHT_DP = 26

/** Pulsing placeholder card shown while the saved list is read. */
@Composable
internal fun WatcherSkeletonCard(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val alpha =
        if (reducedMotion) {
            SKELETON_MAX_ALPHA
        } else {
            val transition = rememberInfiniteTransition(label = "watcher-skeleton")
            val animated by transition.animateFloat(
                initialValue = SKELETON_MIN_ALPHA,
                targetValue = SKELETON_MAX_ALPHA,
                animationSpec = infiniteRepeatable(tween(SKELETON_MILLIS), RepeatMode.Reverse),
                label = "watcher-skeleton-alpha",
            )
            animated
        }
    val bar = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
    ElevatedCard(
        shape = WatcherCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            SkeletonBar(bar, 0.5f)
            SkeletonBar(bar, 0.8f)
            SkeletonBar(bar, 0.35f)
        }
    }
}

@Composable
private fun SkeletonBar(
    color: Color,
    fraction: Float,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth(fraction)
                .height(AppSpacing.m - AppSpacing.xs)
                .clip(AppShapes.small)
                .background(color),
    )
}

private const val SKELETON_MILLIS = 900
private const val SKELETON_MIN_ALPHA = 0.35f
private const val SKELETON_MAX_ALPHA = 0.9f
