package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.app.mdns.MdnsRepositoryImpl
import com.digiinn360.netlab.core.domain.MdnsDiscoveryUseCase
import com.digiinn360.netlab.core.network.mdns.MdnsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MdnsModule {
    @Provides
    @Singleton
    fun provideMdnsRepository(impl: MdnsRepositoryImpl): MdnsRepository = impl

    @Provides
    @Singleton
    fun provideMdnsDiscoveryUseCase(repository: MdnsRepository): MdnsDiscoveryUseCase = MdnsDiscoveryUseCase(repository)
}
