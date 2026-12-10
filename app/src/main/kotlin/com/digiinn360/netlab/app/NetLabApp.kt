package com.digiinn360.netlab.app

import android.app.Application
import com.digiinn360.netlab.app.crash.CrashHandler
import com.digiinn360.netlab.app.crash.CrashReportBuilder
import com.digiinn360.netlab.app.util.AppLogger
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class NetLabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)
        installCrashHandler()
        AppLogger.i("App", "NetLab360 started (versionName=${packageManager.getPackageInfo(packageName, 0).versionName})")
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(
            CrashHandler(
                context = this,
                defaultHandler = defaultHandler,
                onBeforeHandle = { thread, throwable ->
                    try {
                        val safeThread = CrashReportBuilder.safeMetadata(thread.name ?: "unknown")
                        val safeClass = CrashReportBuilder.safeMetadata(throwable.javaClass.name)
                        AppLogger.e("CRASH", "Uncaught $safeClass on thread '$safeThread'")
                    } catch (_: Throwable) {
                        // Never block crash reporting
                    }
                },
            ),
        )
    }
}
