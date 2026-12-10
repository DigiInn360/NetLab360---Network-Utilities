package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.TopologyDiscoveryUseCase
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.topology.TopologyDiscoveryRepository
import com.digiinn360.netlab.core.network.topology.TopologyDiscoveryRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TopologyModule {
    @Provides
    @Singleton
    fun provideTopologyDiscoveryRepository(binder: NetworkBinder): TopologyDiscoveryRepository = TopologyDiscoveryRepositoryImpl(binder = binder)

    @Provides
    @Singleton
    fun provideTopologyDiscoveryUseCase(repository: TopologyDiscoveryRepository): TopologyDiscoveryUseCase = TopologyDiscoveryUseCase(repository)
}
