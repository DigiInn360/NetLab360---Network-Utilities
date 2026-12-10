package com.digiinn360.netlab.app.watcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.digiinn360.netlab.app.MainActivity
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.navigation.NavRoutes
import com.digiinn360.netlab.app.ui.screens.watcher.failureText
import com.digiinn360.netlab.core.network.watcher.WatchCheck
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatchTransition
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts Watcher state-change alerts on the "Watcher alerts" channel. The channel is created
 * lazily on the first alert (or when its settings are opened), so app start-up does no
 * notification work. Tapping an alert opens the Watcher screen.
 */
@Singleton
class WatcherNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        /** True when an alert posted now would be shown. */
        fun canPost(): Boolean = alertsAllowed(context)

        /**
         * Posts the alert for one flip. Targets with alerts muted are skipped (they keep being
         * checked). Alerts are grouped, with a summary once more than one is showing.
         */
        @SuppressLint("MissingPermission") // Checked by canPost() just above the notify call.
        fun notifyTransition(
            target: WatchTarget,
            check: WatchCheck,
            transition: WatchTransition,
        ) {
            if (!target.alertsEnabled || !canPost()) return
            ensureChannel(context)
            val resources = context.resources
            val titleRes =
                when (transition) {
                    WatchTransition.WENT_DOWN -> R.string.watcher_notify_down_title
                    WatchTransition.CAME_UP -> R.string.watcher_notify_up_title
                }
            val title = resources.getString(titleRes, target.displayName)
            val body =
                when (transition) {
                    WatchTransition.WENT_DOWN -> {
                        failureText(resources, check)
                    }

                    WatchTransition.CAME_UP -> {
                        check.latencyMs?.let { resources.getString(R.string.watcher_notify_up_body, it.toInt()) }
                            ?: resources.getString(R.string.watcher_notify_up_body_plain)
                    }
                }
            val notification =
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_watcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setSubText(target.host)
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setWhen(check.timestampMillis)
                    .setShowWhen(true)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setGroup(GROUP_KEY)
                    .setContentIntent(openWatcherIntent())
                    .build()
            val manager = NotificationManagerCompat.from(context)
            // One notification per target: a later flip replaces the earlier one.
            manager.notify(NOTIFICATION_TAG, target.id.hashCode(), notification)
            updateSummary(manager)
        }

        /** Shows a group summary while more than one Watcher alert is up, and removes it otherwise. */
        @SuppressLint("MissingPermission") // Only reached from notifyTransition, after canPost().
        private fun updateSummary(manager: NotificationManagerCompat) {
            val showing =
                context
                    .getSystemService(NotificationManager::class.java)
                    ?.activeNotifications
                    ?.count { it.tag == NOTIFICATION_TAG && it.id != SUMMARY_ID }
                    ?: 0
            if (showing <= 1) {
                manager.cancel(NOTIFICATION_TAG, SUMMARY_ID)
                return
            }
            val text = context.resources.getQuantityString(R.plurals.watcher_notify_summary, showing, showing)
            val summary =
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_watcher)
                    .setContentTitle(text)
                    .setStyle(NotificationCompat.InboxStyle().setSummaryText(text))
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setGroup(GROUP_KEY)
                    .setGroupSummary(true)
                    .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .setContentIntent(openWatcherIntent())
                    .build()
            manager.notify(NOTIFICATION_TAG, SUMMARY_ID, summary)
        }

        /** Opens the app on the Watcher screen; MainActivity only honours allow-listed routes. */
        private fun openWatcherIntent(): PendingIntent {
            val open =
                Intent(context, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_OPEN_ROUTE, NavRoutes.Watcher.BASE_ROUTE)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    )
            return PendingIntent.getActivity(
                context,
                OPEN_WATCHER_REQUEST_CODE,
                open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        companion object {
            const val CHANNEL_ID = "watcher_alerts"
            private const val NOTIFICATION_TAG = "watcher"
            private const val GROUP_KEY = "com.digiinn360.netlab.WATCHER_ALERTS"

            /** Fixed id for the group summary; target alerts use their id's hash. */
            private const val SUMMARY_ID = 0x5741_5443
            private const val OPEN_WATCHER_REQUEST_CODE = 0x5741

            /** Creates the alerts channel if it does not exist yet. */
            fun ensureChannel(context: Context) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) != null) return
                val channel =
                    NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.watcher_channel_name),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply { description = context.getString(R.string.watcher_channel_description) }
                manager.createNotificationChannel(channel)
            }

            /** POST_NOTIFICATIONS is a runtime permission from Android 13; earlier versions grant it. */
            fun hasPostPermission(context: Context): Boolean =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED

            /** Permission granted and notifications not switched off for the app. */
            fun alertsAllowed(context: Context): Boolean = hasPostPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
