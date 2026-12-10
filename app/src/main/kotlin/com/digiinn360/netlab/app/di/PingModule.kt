package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.app.ping.IcmpenguinPingEngine
import com.digiinn360.netlab.core.domain.ContinuousPingUseCase
import com.digiinn360.netlab.core.domain.PingUseCase
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.ping.HttpPingEngine
import com.digiinn360.netlab.core.network.ping.PingEngine
import com.digiinn360.netlab.core.network.ping.PingRepository
import com.digiinn360.netlab.core.network.ping.PingRepositoryImpl
import com.digiinn360.netlab.core.network.ping.ReachabilityPingEngine
import com.digiinn360.netlab.core.network.ping.TcpPingEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PingModule {
    @Provides
    @Singleton
    fun providePingRepository(networkBinder: NetworkBinder): PingRepository =
        PingRepositoryImpl(
            engines = listOf<PingEngine>(IcmpenguinPingEngine(), ReachabilityPingEngine()),
            // TCP and HTTP pings bind to the selected local network for local targets, like Port Scan and HTTP Probe.
            tcpEngine = TcpPingEngine(networkBinder),
            httpEngine = HttpPingEngine(networkBinder),
        )

    @Provides
    @Singleton
    fun providePingUseCase(repository: PingRepository): PingUseCase = PingUseCase(repository)

    @Provides
    @Singleton
    fun provideContinuousPingUseCase(repository: PingRepository): ContinuousPingUseCase = ContinuousPingUseCase(repository)
}
