package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.HttpProbeUseCase
import com.digiinn360.netlab.core.network.httprobe.HttpProbeRepository
import com.digiinn360.netlab.core.network.httprobe.HttpProbeRepositoryImpl
import com.digiinn360.netlab.core.network.net.NetworkBinder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object HttpProbeModule {
    @Provides
    @Singleton
    fun provideHttpProbeRepository(networkBinder: NetworkBinder): HttpProbeRepository = HttpProbeRepositoryImpl(networkBinder)

    @Provides
    @Singleton
    fun provideHttpProbeUseCase(repo: HttpProbeRepository): HttpProbeUseCase = HttpProbeUseCase(repo)
}
