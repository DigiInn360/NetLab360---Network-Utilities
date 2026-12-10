package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.TlsInspectorUseCase
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.tls.TlsInspectorRepository
import com.digiinn360.netlab.core.network.tls.TlsInspectorRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TlsInspectorModule {
    @Provides
    @Singleton
    fun provideTlsInspectorRepository(networkBinder: NetworkBinder): TlsInspectorRepository = TlsInspectorRepositoryImpl(networkBinder)

    @Provides
    @Singleton
    fun provideTlsInspectorUseCase(repo: TlsInspectorRepository): TlsInspectorUseCase = TlsInspectorUseCase(repo)
}
