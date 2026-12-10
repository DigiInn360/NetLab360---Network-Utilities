package com.digiinn360.netlab.app.ui.screens.watcher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.components.hapticAction
import com.digiinn360.netlab.app.ui.theme.AppSpacing
import com.digiinn360.netlab.app.watcher.WatcherNotifier

/** Whether Watcher alerts can be shown, and how to ask for them. */
internal class WatcherAlertsAccess(
    val allowed: Boolean,
    /** True when the system permission dialog can be shown (Android 13+). */
    val canAsk: Boolean,
    val request: () -> Unit,
    val openSettings: () -> Unit,
)

/**
 * Tracks the notification permission and re-reads it on every resume, so turning alerts on in
 * system settings is picked up when the user comes back. [onDenied] runs when the dialog is refused.
 */
@Composable
internal fun rememberWatcherAlertsAccess(onDenied: () -> Unit): WatcherAlertsAccess {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var allowed by remember { mutableStateOf(WatcherNotifier.alertsAllowed(context)) }
    val latestOnDenied by rememberUpdatedState(onDenied)
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) allowed = WatcherNotifier.alertsAllowed(context)
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allowed = WatcherNotifier.alertsAllowed(context)
            if (!granted) latestOnDenied()
        }
    val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    return WatcherAlertsAccess(
        allowed = allowed,
        canAsk = canAsk,
        request = {
            if (canAsk) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings(context)
        },
        openSettings = { openNotificationSettings(context) },
    )
}

private fun openNotificationSettings(context: Context) {
    val intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Some builds lack the per-app page; the in-app note stays as the explanation.
    }
}

/**
 * Opens the system page for the Watcher alerts channel (sound, vibration, importance). The channel
 * is created first, since the page is empty for a channel that does not exist yet.
 */
internal fun openWatcherChannelSettings(context: Context) {
    WatcherNotifier.ensureChannel(context)
    val intent =
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, WatcherNotifier.CHANNEL_ID)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openNotificationSettings(context)
    }
}

/**
 * Whether the system may pause the app in the background (battery optimisation on). Re-read on
 * every resume, so a change made in system settings shows when the user comes back.
 */
@Composable
internal fun rememberBatteryOptimized(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var optimized by remember { mutableStateOf(isBatteryOptimized(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) optimized = isBatteryOptimized(context)
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return optimized
}

private fun isBatteryOptimized(context: Context): Boolean {
    val power = context.getSystemService(PowerManager::class.java) ?: return false
    return !power.isIgnoringBatteryOptimizations(context.packageName)
}

/** Opens the system battery-optimisation list. No permission is needed for this page. */
internal fun openBatterySettings(context: Context) {
    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Some builds hide this page; the note still explains what to look for.
    }
}

/** Dismissible note about phones that pause background apps and delay alerts. */
@Composable
internal fun WatcherBatteryNoteCard(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = WatcherCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Default.BatteryAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(AppSpacing.s))
                Text(
                    text = stringResource(R.string.watcher_battery_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s, Alignment.End),
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
                    Text(stringResource(R.string.watcher_battery_dismiss))
                }
                OutlinedButton(
                    onClick = hapticAction(onOpenSettings),
                    modifier = Modifier.heightIn(min = WatcherMinTouchTarget),
                ) {
                    Text(stringResource(R.string.watcher_battery_settings))
                }
            }
        }
    }
}

/** Plain-language rationale shown before the system dialog, so the request never comes cold. */
@Composable
internal fun WatcherAlertsPromptCard(
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = WatcherCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.m),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(AppSpacing.s))
                Text(
                    text = stringResource(R.string.watcher_alerts_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text = stringResource(R.string.watcher_alerts_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s, Alignment.End),
            ) {
                TextButton(onClick = onNotNow, modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
                    Text(stringResource(R.string.watcher_alerts_not_now))
                }
                Button(onClick = hapticAction(onAllow), modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
                    Text(stringResource(R.string.watcher_alerts_allow))
                }
            }
        }
    }
}

/** Calm note when alerts are off: the tool still works in-app. */
@Composable
internal fun WatcherAlertsOffNote(
    onTurnOn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.NotificationsOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.watcher_alerts_off_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = AppSpacing.s),
        )
        TextButton(onClick = onTurnOn, modifier = Modifier.heightIn(min = WatcherMinTouchTarget)) {
            Text(stringResource(R.string.watcher_alerts_open_settings))
        }
    }
}
