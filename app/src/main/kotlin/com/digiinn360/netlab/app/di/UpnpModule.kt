package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.app.upnp.UpnpRepositoryImpl
import com.digiinn360.netlab.core.domain.UpnpScanUseCase
import com.digiinn360.netlab.core.network.upnp.UpnpRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object UpnpModule {
    @Provides
    @Singleton
    fun provideUpnpRepository(impl: UpnpRepositoryImpl): UpnpRepository = impl

    @Provides
    @Singleton
    fun provideUpnpScanUseCase(repository: UpnpRepository): UpnpScanUseCase = UpnpScanUseCase(repository)
}
