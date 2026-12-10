package com.digiinn360.netlab.app.di

import android.content.Context
import com.digiinn360.netlab.app.platform.AndroidNetInfoReader
import com.digiinn360.netlab.app.platform.NetInfoLocalReader
import com.digiinn360.netlab.core.domain.PublicIpLookupUseCase
import com.digiinn360.netlab.core.network.netinfo.OkHttpPublicIpRepository
import com.digiinn360.netlab.core.network.netinfo.PublicIpRepository
import com.digiinn360.netlab.core.network.traceroute.GeoIpRepository
import com.digiinn360.netlab.core.network.traceroute.TracerouteReverseDnsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetInfoModule {
    @Provides
    @Singleton
    fun provideNetInfoLocalReader(
        @ApplicationContext context: Context,
    ): NetInfoLocalReader = AndroidNetInfoReader(context)

    @Provides
    @Singleton
    fun providePublicIpRepository(): PublicIpRepository = OkHttpPublicIpRepository()

    /** Reverse DNS and geo/ASN reuse the bindings from [TracerouteModule]; they are not re-provided here. */
    @Provides
    @Singleton
    fun providePublicIpLookupUseCase(
        publicIp: PublicIpRepository,
        geoIp: GeoIpRepository,
        reverseDns: TracerouteReverseDnsRepository,
    ): PublicIpLookupUseCase = PublicIpLookupUseCase(publicIp, geoIp, reverseDns)
}
