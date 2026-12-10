package com.digiinn360.netlab.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.theme.AppShapes
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.ui.theme.brandAccent

private val CompactHeroPadding: Dp = 12.dp

/**
 * Standard hero header for all tool screens.
 *
 * Provides an ElevatedCard with a gradient background, icon, title, subtitle,
 * and a trailing help icon button. Screens that need animated icons can pass a
 * custom [iconContent] composable instead of relying on the default.
 */
@Composable
fun ToolHeroHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onHelpClick: (() -> Unit)? = null,
    iconContent: @Composable (() -> Unit)? = null,
) {
    // On short windows (phone landscape) the hero shrinks so the tool's first input and results sit
    // above the fold (PHA-23). The subtitle moves behind the help button in that mode.
    val config = LocalConfiguration.current
    val compact = isCompactHero(config.screenHeightDp, config.screenWidthDp)
    // NetLab 360 hero: a dark instrument panel with a radar glow and faint range rings behind
    // the title, the brand bearing in signal red. DESIGN.md: gradients only as the radar glow.
    val ringColor = MaterialTheme.colorScheme.primary
    ElevatedCard(
        modifier =
            modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, AppShapes.large),
        shape = AppShapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val centre = Offset(size.width * 0.92f, size.height * 0.15f)
                        drawRect(
                            Brush.radialGradient(
                                listOf(ringColor.copy(alpha = 0.20f), Color.Transparent),
                                center = centre,
                                radius = size.width * 0.75f,
                            ),
                        )
                        for (i in 1..4) {
                            drawCircle(
                                color = ringColor.copy(alpha = 0.10f),
                                radius = size.height * 0.45f * i,
                                center = centre,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                    }.padding(if (compact) CompactHeroPadding else AppSpacing.l),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconContent != null) {
                    iconContent()
                } else {
                    // Gradient ring around a solid disc: the white icon sits on solid primary, which keeps
                    // it readable. Putting it on the gradient's tertiary end fails contrast.
                    Box(
                        modifier =
                            Modifier
                                .size(if (compact) 36.dp else 52.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.brandAccent)
                                .padding(if (compact) 2.dp else 2.5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(if (compact) 20.dp else 28.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(AppSpacing.m))

                Column(modifier = Modifier.weight(1f)) {
                    HeroTitleText(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style =
                            if (compact) {
                                MaterialTheme.typography.headlineSmall
                            } else {
                                MaterialTheme.typography.displaySmall
                            },
                    )
                    if (!compact) {
                        // Three lines, not two: a two-line cut removed words that changed the meaning (PHB-21).
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (onHelpClick != null) {
                    IconButton(onClick = onHelpClick, modifier = Modifier.size(ToolTouchTargetSize)) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(R.string.action_help),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Hero title that starts at displaySmall and shrinks until the text fits on
 * one line, so long tool names ("Wake-on-LAN", "Subnet Calculator") never
 * truncate with an ellipsis.
 */
@Composable
fun HeroTitleText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
) {
    val baseStyle = style
    var textStyle by remember(text, baseStyle) { mutableStateOf(baseStyle) }
    var ready by remember(text, baseStyle) { mutableStateOf(false) }

    Text(
        text = text,
        style = textStyle,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier =
            modifier
                .semantics { heading() }
                .let { if (ready) it else it.alpha(0f) },
        onTextLayout = { result ->
            if (result.didOverflowWidth) {
                textStyle = textStyle.copy(fontSize = textStyle.fontSize * 0.92f)
            } else {
                ready = true
            }
        },
    )
}
