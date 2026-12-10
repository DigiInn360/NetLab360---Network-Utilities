package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.app.BuildConfig
import com.digiinn360.netlab.core.domain.WhoisLookupUseCase
import com.digiinn360.netlab.core.network.whois.RdapClient
import com.digiinn360.netlab.core.network.whois.WhoisRepository
import com.digiinn360.netlab.core.network.whois.WhoisRepositoryImpl
import com.digiinn360.netlab.core.network.whois.rdapUserAgent
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object WhoisModule {
    @Provides
    @Singleton
    fun provideRdapClient(): RdapClient = RdapClient(userAgent = rdapUserAgent(BuildConfig.VERSION_NAME))

    @Provides
    @Singleton
    fun provideWhoisRepository(rdapClient: RdapClient): WhoisRepository = WhoisRepositoryImpl(rdapClient = rdapClient)

    @Provides
    @Singleton
    fun provideWhoisLookupUseCase(repo: WhoisRepository): WhoisLookupUseCase = WhoisLookupUseCase(repo)
}
