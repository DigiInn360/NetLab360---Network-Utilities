package com.digiinn360.netlab.app.watcher

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps the background Watcher job in step with the watch list. */
fun interface WatcherWorkScheduler {
    /** Schedules the periodic job when [anyEnabled], cancels it otherwise. Safe to call repeatedly. */
    fun sync(anyEnabled: Boolean)
}

/**
 * WorkManager-backed scheduler. One unique periodic job at Android's 15-minute floor, kept (not
 * replaced) when it already exists so its timing is not reset each time the screen opens. The job
 * only runs online, so a phone with no network does not report every target as down.
 */
@Singleton
class WorkManagerWatcherScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : WatcherWorkScheduler {
        override fun sync(anyEnabled: Boolean) {
            val workManager = WorkManager.getInstance(context)
            if (anyEnabled) {
                val request =
                    PeriodicWorkRequestBuilder<WatcherWorker>(PERIOD_MINUTES, TimeUnit.MINUTES)
                        .setConstraints(
                            Constraints
                                .Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED)
                                .build(),
                        ).build()
                workManager.enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            } else {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }

        companion object {
            const val UNIQUE_WORK_NAME = "watcher_periodic_checks"
            private const val PERIOD_MINUTES = 15L
        }
    }
