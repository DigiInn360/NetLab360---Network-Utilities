package com.digiinn360.netlab.app.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.digiinn360.netlab.app.data.WatcherDataStore
import com.digiinn360.netlab.app.data.WatcherSettingsDataStore
import com.digiinn360.netlab.app.data.WatcherSettingsStore
import com.digiinn360.netlab.app.watcher.WatcherWorkScheduler
import com.digiinn360.netlab.app.watcher.WorkManagerWatcherScheduler
import com.digiinn360.netlab.core.domain.WatcherUseCase
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.ping.PingRepository
import com.digiinn360.netlab.core.network.watcher.HttpWatcherProbe
import com.digiinn360.netlab.core.network.watcher.IcmpWatcherProbe
import com.digiinn360.netlab.core.network.watcher.MethodWatcherProbe
import com.digiinn360.netlab.core.network.watcher.TcpWatcherProbe
import com.digiinn360.netlab.core.network.watcher.WatcherProbe
import com.digiinn360.netlab.core.network.watcher.WatcherRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object WatcherModule {
    @Provides
    @Singleton
    fun provideWatcherRepository(prefs: DataStore<Preferences>): WatcherRepository = WatcherDataStore(prefs)

    @Provides
    @Singleton
    fun provideWatcherSettingsStore(prefs: DataStore<Preferences>): WatcherSettingsStore = WatcherSettingsDataStore(prefs)

    /** ICMP reuses the Ping tool's repository (ICMP engine with reachability fallback). */
    @Provides
    @Singleton
    fun provideWatcherProbe(
        pingRepository: PingRepository,
        networkBinder: NetworkBinder,
    ): WatcherProbe =
        MethodWatcherProbe(
            icmp = IcmpWatcherProbe(pingRepository),
            tcp = TcpWatcherProbe(binder = networkBinder),
            http = HttpWatcherProbe(),
        )

    @Provides
    @Singleton
    fun provideWatcherUseCase(
        repository: WatcherRepository,
        probe: WatcherProbe,
    ): WatcherUseCase = WatcherUseCase(repository, probe)

    @Provides
    @Singleton
    fun provideWatcherWorkScheduler(impl: WorkManagerWatcherScheduler): WatcherWorkScheduler = impl
}
