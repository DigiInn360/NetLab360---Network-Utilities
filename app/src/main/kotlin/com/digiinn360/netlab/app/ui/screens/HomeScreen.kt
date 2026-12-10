package com.digiinn360.netlab.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.NextStep
import com.digiinn360.netlab.app.ui.components.RadarScope
import com.digiinn360.netlab.app.ui.components.bottomScrollEdgeFade
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.components.homeGridColumns
import com.digiinn360.netlab.app.ui.components.isCompactHero
import com.digiinn360.netlab.app.ui.components.isCompactHeroHeight
import com.digiinn360.netlab.app.ui.components.nextStepRoute
import com.digiinn360.netlab.app.ui.components.pressScale
import com.digiinn360.netlab.app.ui.components.rememberReducedMotion
import com.digiinn360.netlab.app.ui.navigation.MORE_TOOL_SECTIONS
import com.digiinn360.netlab.app.ui.navigation.NavRoutes
import com.digiinn360.netlab.app.ui.navigation.ToolInfo
import com.digiinn360.netlab.app.ui.navigation.ToolSection
import com.digiinn360.netlab.app.ui.navigation.ToolSource
import com.digiinn360.netlab.app.ui.screens.home.HomeNetworkCard
import com.digiinn360.netlab.app.ui.screens.home.HomeNetworkState
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.app.ui.theme.brandAccent
import kotlinx.coroutines.delay

object HomeScreenTestTags {
    const val TOOL_GRID = "home_tool_grid"
    const val BRAND_LINK = "home_brand_link"
}

/** Bearing marker printed before each tool sector, as on digiinn360.com (000°, 090°, …). */
internal fun sectorBearing(
    index: Int,
    sectors: Int,
): String {
    val degrees = if (sectors <= 0) 0 else (index * 360 / sectors) % 360
    return "%03d°".format(degrees)
}

/**
 * Home: the radar hero, the "Your network" card and the tool sectors. [network] is null when no
 * network source is wired (for example in isolated UI tests), which leaves the card out.
 * [onHandoff] opens a tool with a prefilled target so Back returns here.
 */
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    network: HomeNetworkState? = null,
    onHandoff: (String) -> Unit = onNavigate,
) {
    val config = LocalConfiguration.current
    val compact = isCompactHero(config.screenHeightDp, config.screenWidthDp)
    // Short landscape windows keep the network card to one row so the tools stay in view.
    val compactNetworkCard = isCompactHeroHeight(config.screenHeightDp)
    val groups = groupBySection(MORE_TOOL_SECTIONS, NavRoutes.allTools) { it.route }
    val sectionOffsets = groups.runningFold(0) { acc, group -> acc + group.second.size }

    // Cards stagger in once, on the grid's first appearance only; recycled rows skip it.
    var gridAppeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(NavRoutes.allTools.size * STAGGER_MS + AppMotion.DurationMedium)
        gridAppeared = true
    }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        val columns = homeGridColumns(availableWidthDp = maxWidth.value.toInt() - 32)
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .bottomScrollEdgeFade(canScrollForward = listState.canScrollForward)
                    .testTag(HomeScreenTestTags.TOOL_GRID),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "hero") { HomeHero(compact = compact) }

            if (network != null) {
                item(key = "your-network") {
                    HomeNetworkCard(
                        state = network,
                        compact = compactNetworkCard,
                        onScanNetwork = { onNavigate(NavRoutes.Lan.route) },
                        onPingRouter = { gateway ->
                            nextStepRoute(NextStep.PING, gateway, ToolSource.HOME)?.let(onHandoff)
                        },
                    )
                }
            }

            groups.forEachIndexed { sectionIndex, (section, tools) ->
                val sectionBase = sectionOffsets[sectionIndex]
                item(key = "section-${section.labelRes}") {
                    SectorHeader(
                        bearing = sectorBearing(sectionIndex, groups.size),
                        label = stringResource(section.labelRes),
                        count = tools.size,
                        modifier = Modifier.padding(top = if (sectionIndex == 0) 4.dp else 14.dp),
                    )
                }
                itemsIndexed(tools.chunked(columns), key = { _, row -> row.first().route }) { rowIndex, row ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEachIndexed { column, tool ->
                            ToolTile(
                                tool = tool,
                                delayMs = (sectionBase + rowIndex * columns + column) * STAGGER_MS.toInt(),
                                skipEntrance = gridAppeared,
                                onClick = hapticAction { onNavigate(tool.route) },
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            item(key = "brand-footer") { BrandFooter() }
        }
    }
}

private const val STAGGER_MS = 35L

@Composable
private fun HomeHero(compact: Boolean) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(AppMotion.DurationLong, easing = AppMotion.EaseOut),
        label = "hero-enter",
    )
    val radarSize: Dp = if (compact) 72.dp else 132.dp
    val colors = MaterialTheme.colorScheme

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = progress
                    translationY = (1f - progress) * 24f
                }.clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(colors.primary.copy(alpha = 0.18f), colors.surfaceContainer),
                        radius = 700f,
                    ),
                ).border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                .padding(horizontal = 20.dp, vertical = if (compact) 12.dp else 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.brand_kicker),
                    style = MonoText.label,
                    color = MaterialTheme.brandAccent,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.app_name_full),
                    style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (!compact) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.brand_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.home_tool_count, NavRoutes.allTools.size),
                        style = MonoText.label,
                        color = colors.primary,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            RadarScope(
                ringColor = colors.primary.copy(alpha = 0.85f),
                sweepColor = MaterialTheme.brandAccent,
                contactColor = MaterialTheme.brandAccent,
                contacts = listOf(38f to 0.62f, 205f to 0.4f, 300f to 0.82f),
                modifier = Modifier.size(radarSize),
            )
        }
    }
}

@Composable
private fun SectorHeader(
    bearing: String,
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = bearing, style = MonoText.label, color = MaterialTheme.brandAccent)
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "%02d".format(count),
            style = MonoText.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Splits [items] into the [sections] they belong to, keeping each section's own order and
 * dropping sections that have no matching items. Items whose route is in no section are left out.
 */
internal fun <T> groupBySection(
    sections: List<ToolSection>,
    items: List<T>,
    routeOf: (T) -> String,
): List<Pair<ToolSection, List<T>>> {
    val byRoute = items.associateBy(routeOf)
    return sections
        .map { section -> section to section.routes.mapNotNull { byRoute[it] } }
        .filter { (_, members) -> members.isNotEmpty() }
}

@Composable
private fun ToolTile(
    tool: ToolInfo,
    delayMs: Int,
    skipEntrance: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    var visible by remember { mutableStateOf(skipEntrance) }
    LaunchedEffect(Unit) {
        if (!skipEntrance) {
            delay(delayMs.toLong())
            visible = true
        }
    }
    val enter by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(260, easing = AppMotion.EaseOut),
        label = "tile-enter-${tool.route}",
    )
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme

    Card(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
        modifier =
            modifier
                .graphicsLayer {
                    alpha = enter
                    if (!reducedMotion) {
                        val s = 0.96f + 0.04f * enter
                        scaleX = s
                        scaleY = s
                        translationY = (1f - enter) * 12f
                    }
                }.pressScale(interaction)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp))
                .heightIn(min = 112.dp)
                .semantics(mergeDescendants = true) { role = Role.Button },
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(21.dp),
                )
            }
            Text(
                text = stringResource(tool.labelRes),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                minLines = 1,
            )
            Text(
                text = stringResource(tool.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BrandFooter() {
    val uriHandler = LocalUriHandler.current
    val url = stringResource(R.string.brand_website_link)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.brand_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = hapticAction { runCatching { uriHandler.openUri(url) } },
            modifier = Modifier.heightIn(min = 48.dp).testTag(HomeScreenTestTags.BRAND_LINK),
        ) {
            Text(text = stringResource(R.string.brand_website_label), style = MonoText.label)
        }
    }
}
