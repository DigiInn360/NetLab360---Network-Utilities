package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.app.traceroute.BoundedTracerouteReverseDnsLookup
import com.digiinn360.netlab.app.traceroute.IcmpEnginTracerouteRepositoryImpl
import com.digiinn360.netlab.app.traceroute.currentDeviceAddresses
import com.digiinn360.netlab.core.domain.TracerouteUseCase
import com.digiinn360.netlab.core.network.traceroute.GeoIpRepository
import com.digiinn360.netlab.core.network.traceroute.GeoIpRepositoryImpl
import com.digiinn360.netlab.core.network.traceroute.TracerouteRepository
import com.digiinn360.netlab.core.network.traceroute.TracerouteReverseDnsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TracerouteModule {
    @Provides
    @Singleton
    fun provideTracerouteRepository(): TracerouteRepository = IcmpEnginTracerouteRepositoryImpl()

    @Provides
    @Singleton
    fun provideGeoIpRepository(): GeoIpRepository = GeoIpRepositoryImpl()

    @Provides
    @Singleton
    fun provideTracerouteReverseDnsRepository(): TracerouteReverseDnsRepository = BoundedTracerouteReverseDnsLookup()

    @Provides
    @Singleton
    fun provideTracerouteUseCase(
        tracerouteRepository: TracerouteRepository,
        geoIpRepository: GeoIpRepository,
        reverseDnsRepository: TracerouteReverseDnsRepository,
    ): TracerouteUseCase =
        TracerouteUseCase(
            tracerouteRepository,
            geoIpRepository,
            reverseDnsRepository,
            localAddresses = ::currentDeviceAddresses,
        )
}
