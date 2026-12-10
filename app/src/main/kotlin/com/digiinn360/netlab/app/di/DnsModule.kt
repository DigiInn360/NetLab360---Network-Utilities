package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.DnsLookupUseCase
import com.digiinn360.netlab.core.network.dns.DnsRepository
import com.digiinn360.netlab.core.network.dns.DnsRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DnsModule {
    @Provides
    @Singleton
    fun provideDnsRepository(): DnsRepository = DnsRepositoryImpl()

    @Provides
    @Singleton
    fun provideDnsLookupUseCase(repository: DnsRepository): DnsLookupUseCase = DnsLookupUseCase(repository)
}
