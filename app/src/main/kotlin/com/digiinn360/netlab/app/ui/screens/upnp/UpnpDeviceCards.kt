@file:Suppress("FunctionNaming")

package com.digiinn360.netlab.app.ui.screens.upnp

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.HostNextStepsRow
import com.digiinn360.netlab.app.ui.components.NextStep
import com.digiinn360.netlab.app.ui.components.ToolTouchTargetSize
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.components.pressScale
import com.digiinn360.netlab.app.ui.components.rememberCopyWithFeedback
import com.digiinn360.netlab.app.ui.components.rememberReducedMotion
import com.digiinn360.netlab.app.ui.navigation.ToolSource
import com.digiinn360.netlab.app.ui.theme.AppMotion
import com.digiinn360.netlab.app.ui.theme.AppShapes
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.ui.theme.MonoText
import com.digiinn360.netlab.core.domain.UpnpResults
import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpClassifier
import com.digiinn360.netlab.core.network.upnp.UpnpDescriptionStatus
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpService

private const val CHEVRON_EXPANDED_DEGREES = 180f
private const val SHIMMER_MILLIS = 900
private const val SHIMMER_MIN_ALPHA = 0.3f
private const val SHIMMER_MAX_ALPHA = 0.8f

private val NEXT_STEPS = listOf(NextStep.PING, NextStep.PORTS, NextStep.HTTP)

@StringRes
internal fun UpnpCategory.labelRes(): Int =
    when (this) {
        UpnpCategory.ROUTER -> R.string.upnp_category_router
        UpnpCategory.ACCESS_POINT -> R.string.upnp_category_access_point
        UpnpCategory.MEDIA_RENDERER -> R.string.upnp_category_media_renderer
        UpnpCategory.STREAMING -> R.string.upnp_category_streaming
        UpnpCategory.SPEAKER -> R.string.upnp_category_speaker
        UpnpCategory.MEDIA_SERVER -> R.string.upnp_category_media_server
        UpnpCategory.PRINTER -> R.string.upnp_category_printer
        UpnpCategory.CAMERA -> R.string.upnp_category_camera
        UpnpCategory.SMART_HOME -> R.string.upnp_category_smart_home
        UpnpCategory.OTHER -> R.string.upnp_category_other
    }

internal fun UpnpCategory.icon(): ImageVector =
    when (this) {
        UpnpCategory.ROUTER -> Icons.Default.Router
        UpnpCategory.ACCESS_POINT -> Icons.Default.Wifi
        UpnpCategory.MEDIA_RENDERER -> Icons.Default.Tv
        UpnpCategory.STREAMING -> Icons.Default.Cast
        UpnpCategory.SPEAKER -> Icons.Default.Speaker
        UpnpCategory.MEDIA_SERVER -> Icons.Default.Storage
        UpnpCategory.PRINTER -> Icons.Default.Print
        UpnpCategory.CAMERA -> Icons.Default.Videocam
        UpnpCategory.SMART_HOME -> Icons.Default.Lightbulb
        UpnpCategory.OTHER -> Icons.Default.DevicesOther
    }

/** Group title: category icon, label and count; read by TalkBack as one heading. */
@Composable
internal fun UpnpCategoryHeader(
    category: UpnpCategory,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = AppSpacing.s).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
    ) {
        Icon(category.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(category.labelRes()),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(text = count.toString(), style = MonoText.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The security observation, shown once above the results when any router allows port mapping.
 * A warning, not an alarm: a neutral container with an error-coloured icon, what it means in one
 * line, three steps to turn it off, and a button to the router page when the router has one.
 */
@Composable
internal fun UpnpPortMappingCard(
    routers: List<UpnpDevice>,
    onOpenWebPage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val routerPage = routers.firstNotNullOfOrNull { it.presentationUrl }
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = colors.secondaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = colors.error)
                Text(
                    text = stringResource(R.string.upnp_port_mapping_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSecondaryContainer,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text = stringResource(R.string.upnp_port_mapping_why),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSecondaryContainer,
            )
            routers.forEach { router ->
                Text(
                    text =
                        stringResource(
                            R.string.upnp_port_mapping_device,
                            UpnpResults.displayName(router),
                            UpnpFormatting.address(router),
                        ),
                    style = MonoText.body,
                    color = colors.onSecondaryContainer,
                )
            }
            Text(
                text = stringResource(R.string.upnp_port_mapping_steps_heading),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSecondaryContainer,
                modifier = Modifier.padding(top = AppSpacing.xs),
            )
            PORT_MAPPING_STEPS.forEachIndexed { index, step ->
                UpnpNumberedStep(index + 1, step, textColor = colors.onSecondaryContainer)
            }
            routerPage?.let { url ->
                FilledTonalButton(
                    onClick = hapticAction { onOpenWebPage(url) },
                    modifier = Modifier.heightIn(min = ToolTouchTargetSize),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(AppSpacing.s))
                    Text(stringResource(R.string.upnp_open_router_page))
                }
            }
        }
    }
}

private val PORT_MAPPING_STEPS =
    listOf(
        R.string.upnp_port_mapping_step_1,
        R.string.upnp_port_mapping_step_2,
        R.string.upnp_port_mapping_step_3,
    )

/**
 * One device: tap to expand its services, web page link, Copy details and next-step handoffs.
 * [scanning] says whether details may still arrive, so "Reading details" ends with the scan.
 */
@Suppress("LongParameterList") // Device, its display state and its two callbacks.
@Composable
internal fun UpnpDeviceCard(
    device: UpnpDevice,
    labels: UpnpShareLabels,
    scanning: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenWebPage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val stateText = stringResource(if (expanded) R.string.upnp_state_expanded else R.string.upnp_state_collapsed)
    val clickLabel = stringResource(if (expanded) R.string.upnp_a11y_collapse else R.string.upnp_a11y_expand)
    ElevatedCard(
        modifier = modifier.fillMaxWidth().pressScale(interaction),
        shape = AppShapes.large,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(),
                        onClickLabel = clickLabel,
                        role = Role.Button,
                        onClick = onToggle,
                    ).semantics { stateDescription = stateText }
                    .padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            DeviceSummary(device, labels.names, scanning, expanded)
            DeviceChips(device)
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(AppMotion.enter()) + fadeIn(AppMotion.enter()),
                exit = shrinkVertically(AppMotion.exit()) + fadeOut(AppMotion.exit()),
            ) {
                DeviceDetails(device, labels, scanning, onOpenWebPage)
            }
        }
    }
}

@Composable
private fun DeviceSummary(
    device: UpnpDevice,
    names: UpnpNameLabels,
    scanning: Boolean,
    expanded: Boolean,
) {
    val reading = scanning && device.descriptionStatus == UpnpDescriptionStatus.PENDING
    val shownName = upnpDeviceName(device, names)
    val address = UpnpFormatting.address(device)
    val makerModel = makerModelLine(device)
    val categoryLabel = stringResource(device.category.labelRes())
    val description =
        listOfNotNull(
            stringResource(R.string.upnp_a11y_device, shownName, categoryLabel, address),
            stringResource(R.string.upnp_a11y_port_mapping).takeIf { device.portMappingAvailable },
            stringResource(R.string.upnp_a11y_reading).takeIf { reading },
        ).joinToString(separator = ", ")
    val rotation by animateFloatAsState(
        targetValue = if (expanded) CHEVRON_EXPANDED_DEGREES else 0f,
        animationSpec = AppMotion.enter(),
        label = "upnp-chevron",
    )
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.m),
    ) {
        CategoryBadge(device.category)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                shownName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            when {
                makerModel != null -> {
                    Text(
                        makerModel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                reading -> {
                    ReadingDetailsText()
                }
            }
            Text(address, style = MonoText.body, color = MaterialTheme.colorScheme.primary)
        }
        Icon(
            Icons.Default.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(rotation),
        )
    }
}

/** "Maker · Model number", or whichever part is known. */
@Composable
private fun makerModelLine(device: UpnpDevice): String? {
    val maker = device.manufacturer
    val model = UpnpFormatting.modelLine(device)
    val joined = if (maker != null && model != null) stringResource(R.string.upnp_maker_model, maker, model) else null
    return joined ?: maker ?: model
}

@Composable
private fun CategoryBadge(category: UpnpCategory) {
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            category.icon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceChips(device: UpnpDevice) {
    val typeLabel = UpnpFormatting.deviceTypeLabel(device)
    if (typeLabel == null && !device.portMappingAvailable) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        typeLabel?.let {
            InfoChip(it, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        }
        if (device.portMappingAvailable) {
            InfoChip(
                stringResource(R.string.upnp_port_mapping_chip),
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

/** A non-interactive pill label (deviceType, warnings). */
@Composable
private fun InfoChip(
    text: String,
    container: Color,
    content: Color,
) {
    Surface(shape = AppShapes.pill, color = container, contentColor = content) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DeviceDetails(
    device: UpnpDevice,
    labels: UpnpShareLabels,
    scanning: Boolean,
    onOpenWebPage: (String) -> Unit,
) {
    val copy = rememberCopyWithFeedback()
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.s), modifier = Modifier.padding(top = AppSpacing.xs)) {
        DescriptionStatusNote(device.descriptionStatus, scanning)
        device.modelDescription?.let { LabeledValue(stringResource(R.string.upnp_about_label), it, mono = false) }
        device.server?.let { LabeledValue(stringResource(R.string.upnp_server_label), it, mono = true) }
        ServicesList(device)
        FlowRowActions {
            device.presentationUrl?.let { url ->
                FilledTonalButton(
                    onClick = hapticAction { onOpenWebPage(url) },
                    modifier = Modifier.heightIn(min = ToolTouchTargetSize),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(AppSpacing.s))
                    Text(stringResource(R.string.upnp_open_web_page))
                }
            }
            TextButton(
                onClick = { copy(buildUpnpDeviceDetails(device, labels)) },
                modifier = Modifier.heightIn(min = ToolTouchTargetSize),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.s))
                Text(stringResource(R.string.upnp_copy_details))
            }
        }
        HostNextStepsRow(host = device.ipAddress, source = ToolSource.UPNP, steps = NEXT_STEPS)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowActions(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        content()
    }
}

@Composable
private fun DescriptionStatusNote(
    status: UpnpDescriptionStatus,
    scanning: Boolean,
) {
    val text =
        when (status) {
            UpnpDescriptionStatus.FAILED -> {
                stringResource(R.string.upnp_status_failed)
            }

            UpnpDescriptionStatus.REFUSED_NON_LOCAL -> {
                stringResource(R.string.upnp_status_refused)
            }

            UpnpDescriptionStatus.LOCATION_MISMATCH -> {
                stringResource(R.string.upnp_status_mismatch)
            }

            // Once the scan is over a pending device never sent a details link; nothing more will come.
            UpnpDescriptionStatus.PENDING -> {
                stringResource(if (scanning) R.string.upnp_reading_details else R.string.upnp_status_no_location)
            }

            UpnpDescriptionStatus.LOADED -> {
                null
            }
        } ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.s), verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Default.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LabeledValue(
    label: String,
    value: String,
    mono: Boolean,
) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = if (mono) MonoText.body else MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ServicesList(device: UpnpDevice) {
    if (device.descriptionStatus != UpnpDescriptionStatus.LOADED) return
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        Text(
            text = pluralStringResource(R.plurals.upnp_services_heading, device.services.size, device.services.size),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (device.services.isEmpty()) {
            Text(stringResource(R.string.upnp_no_services), style = MaterialTheme.typography.bodySmall)
        }
        val colors = MaterialTheme.colorScheme
        device.services.forEach { service ->
            Text(
                text = UpnpFormatting.serviceLabel(service.serviceType),
                style = MonoText.body,
                color = if (service.isPortMapping()) colors.error else colors.onSurface,
            )
        }
    }
}

private fun UpnpService.isPortMapping(): Boolean = UpnpClassifier.hasPortMapping(listOf(this))

/**
 * "Reading details..." while a description is being fetched: the text pulses gently (a text
 * shimmer) and holds still with reduced motion. It only shows while the scan runs, so it ends.
 */
@Composable
private fun ReadingDetailsText() {
    val reducedMotion = rememberReducedMotion()
    val alpha =
        if (reducedMotion) {
            SHIMMER_MAX_ALPHA
        } else {
            val transition = rememberInfiniteTransition(label = "upnp-reading")
            val animated by transition.animateFloat(
                initialValue = SHIMMER_MIN_ALPHA,
                targetValue = SHIMMER_MAX_ALPHA,
                animationSpec =
                    infiniteRepeatable(
                        tween(durationMillis = SHIMMER_MILLIS, easing = AppMotion.EaseInOut),
                        RepeatMode.Reverse,
                    ),
                label = "upnp-reading-alpha",
            )
            animated
        }
    Text(
        text = stringResource(R.string.upnp_reading_details),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.graphicsLayer { this.alpha = alpha },
    )
}
