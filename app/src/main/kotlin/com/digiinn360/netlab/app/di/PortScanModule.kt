package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.PortScanUseCase
import com.digiinn360.netlab.core.network.MonotonicClock
import com.digiinn360.netlab.core.network.SystemMonotonicClock
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.portscan.PortScanRepository
import com.digiinn360.netlab.core.network.portscan.PortScanRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PortScanModule {
    @Provides
    @Singleton
    fun provideMonotonicClock(): MonotonicClock = SystemMonotonicClock

    @Provides
    @Singleton
    fun providePortScanRepository(binder: NetworkBinder): PortScanRepository = PortScanRepositoryImpl(binder = binder)

    @Provides
    @Singleton
    fun providePortScanUseCase(repository: PortScanRepository): PortScanUseCase = PortScanUseCase(repository)
}
