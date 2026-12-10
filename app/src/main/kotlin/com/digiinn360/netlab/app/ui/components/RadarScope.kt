package com.digiinn360.netlab.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** True when the user has turned animations off (Developer options or Accessibility). */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * The NetLab 360 radar scope: range rings, cross hairs, a sweep and optional contacts.
 * The sweep turns once every [periodMs] while [live] is true; with reduced motion or when
 * [live] is false it rests at a fixed bearing.
 *
 * @param contacts bearings (degrees, 0 = north, clockwise) and range (0..1) of blips to draw
 */
@Composable
fun RadarScope(
    ringColor: Color,
    sweepColor: Color,
    contactColor: Color,
    modifier: Modifier = Modifier,
    live: Boolean = true,
    periodMs: Int = 4_000,
    contacts: List<Pair<Float, Float>> = emptyList(),
    rings: Int = 3,
) {
    val reducedMotion = rememberReducedMotion()
    val animate = live && !reducedMotion
    val bearing =
        if (animate) {
            val transition = rememberInfiniteTransition(label = "radar")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
                label = "radar-sweep",
            )
            angle
        } else {
            RESTING_BEARING
        }

    Canvas(modifier = modifier) {
        val radius = min(size.width, size.height) / 2f * 0.96f
        val centre = Offset(size.width / 2f, size.height / 2f)
        drawRings(centre, radius, rings, ringColor)
        drawSweep(centre, radius, bearing, sweepColor)
        contacts.forEach { (contactBearing, range) ->
            drawContact(centre, radius, contactBearing, range, bearing, contactColor, animate)
        }
        drawCircle(color = ringColor.copy(alpha = 1f), radius = radius * 0.035f, center = centre)
    }
}

private const val RESTING_BEARING = 58f
private const val SWEEP_ARC = 70f

private fun DrawScope.drawRings(
    centre: Offset,
    radius: Float,
    rings: Int,
    color: Color,
) {
    val strokeWidth = radius * 0.012f
    for (i in 1..rings) {
        val alpha = 0.25f + 0.55f * (i.toFloat() / rings)
        drawCircle(color.copy(alpha = color.alpha * alpha), radius * i / rings, centre, style = Stroke(strokeWidth))
    }
    val hair = color.copy(alpha = color.alpha * 0.22f)
    drawLine(hair, Offset(centre.x - radius, centre.y), Offset(centre.x + radius, centre.y), strokeWidth * 0.8f)
    drawLine(hair, Offset(centre.x, centre.y - radius), Offset(centre.x, centre.y + radius), strokeWidth * 0.8f)
    // Bearing ticks every 30°, longer at the cardinal points.
    for (deg in 0 until 360 step 30) {
        val rad = Math.toRadians(deg.toDouble() - 90.0)
        val inner = if (deg % 90 == 0) 0.9f else 0.94f
        drawLine(
            color.copy(alpha = color.alpha * 0.6f),
            Offset(centre.x + radius * inner * cos(rad).toFloat(), centre.y + radius * inner * sin(rad).toFloat()),
            Offset(centre.x + radius * cos(rad).toFloat(), centre.y + radius * sin(rad).toFloat()),
            strokeWidth,
        )
    }
}

private fun DrawScope.drawSweep(
    centre: Offset,
    radius: Float,
    bearing: Float,
    color: Color,
) {
    rotate(degrees = bearing - 90f, pivot = centre) {
        // The sweep trails counter-clockwise behind its leading edge, fading out.
        drawArc(
            brush =
                Brush.sweepGradient(
                    0f to Color.Transparent,
                    (1f - SWEEP_ARC / 360f) to Color.Transparent,
                    1f to color.copy(alpha = color.alpha * 0.55f),
                    center = centre,
                ),
            startAngle = -SWEEP_ARC,
            sweepAngle = SWEEP_ARC,
            useCenter = true,
            topLeft = Offset(centre.x - radius, centre.y - radius),
            size =
                androidx.compose.ui.geometry
                    .Size(radius * 2, radius * 2),
        )
        drawLine(color, centre, Offset(centre.x + radius, centre.y), radius * 0.018f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawContact(
    centre: Offset,
    radius: Float,
    contactBearing: Float,
    range: Float,
    sweepBearing: Float,
    color: Color,
    animate: Boolean,
) {
    val rad = Math.toRadians(contactBearing.toDouble() - 90.0)
    val point =
        Offset(
            centre.x + radius * range * cos(rad).toFloat(),
            centre.y + radius * range * sin(rad).toFloat(),
        )
    // A contact glows brightest just after the sweep passes it, then fades (like a phosphor screen).
    val since = ((sweepBearing - contactBearing) % 360f + 360f) % 360f
    val glow = if (animate) (1f - since / 360f).coerceIn(0.35f, 1f) else 1f
    drawCircle(color.copy(alpha = color.alpha * glow * 0.35f), radius * 0.075f, point)
    drawCircle(color.copy(alpha = color.alpha * glow), radius * 0.035f, point)
}
