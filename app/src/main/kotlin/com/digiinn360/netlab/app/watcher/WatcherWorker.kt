package com.digiinn360.netlab.app.watcher

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.digiinn360.netlab.app.data.WatcherSettingsStore
import com.digiinn360.netlab.app.util.AppLogger
import com.digiinn360.netlab.core.domain.WatcherUseCase
import com.digiinn360.netlab.core.network.watcher.WatcherHosts
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlin.coroutines.cancellation.CancellationException

/** Dependencies the worker pulls from the Hilt graph; WorkManager builds the worker itself. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WatcherWorkerEntryPoint {
    fun watcherUseCase(): WatcherUseCase

    fun watcherNotifier(): WatcherNotifier

    fun watcherSettings(): WatcherSettingsStore
}

/**
 * Periodic background run: checks every enabled target that is due and posts an alert only for
 * targets whose state flipped (and whose alerts are not muted). Local-only targets (private,
 * link-local, loopback, `.local`) are skipped while the phone is not on Wi-Fi or Ethernet: over
 * mobile data they cannot answer, and recording that would raise a false "down" alert. Created by
 * WorkManager's default factory (no hilt-work), so its dependencies come from
 * [WatcherWorkerEntryPoint].
 */
class WatcherWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    @Suppress("TooGenericExceptionCaught") // One failed run must not cancel the periodic job.
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, WatcherWorkerEntryPoint::class.java)
        return try {
            val onLocalNetwork = isOnLocalNetwork(applicationContext)
            val outcomes =
                deps.watcherUseCase().runDueChecks(graceMillis = GRACE_MILLIS) { target ->
                    shouldCheckInBackground(target.host, onLocalNetwork)
                }
            val notifier = deps.watcherNotifier()
            outcomes.forEach { outcome ->
                outcome.transition?.let { notifier.notifyTransition(outcome.target, outcome.check, it) }
            }
            deps.watcherSettings().setLastBackgroundRun(System.currentTimeMillis())
            AppLogger.d(TAG, "Background run checked ${outcomes.size} target(s)")
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AppLogger.e(TAG, "Background run failed", error)
            Result.retry()
        }
    }

    internal companion object {
        private const val TAG = "Watcher"

        /** A local-only host is checked in the background only while on a local network. Pure. */
        fun shouldCheckInBackground(
            host: String,
            onLocalNetwork: Boolean,
        ): Boolean = onLocalNetwork || !WatcherHosts.isPrivateHost(host)

        /** True when the active network is Wi-Fi or Ethernet, where LAN hosts are reachable. */
        fun isOnLocalNetwork(context: Context): Boolean {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
            return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }

        /**
         * Periodic work can start a little early within its flex window. A target last checked
         * 14 minutes ago on a 15-minute interval still counts as due, instead of waiting 30.
         */
        private const val GRACE_MILLIS = 2 * 60_000L
    }
}
