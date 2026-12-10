package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.app.lan.IcmpenguinIcmpProbe
import com.digiinn360.netlab.core.domain.LanScanUseCase
import com.digiinn360.netlab.core.network.lan.ArpFileMacResolver
import com.digiinn360.netlab.core.network.lan.IcmpProbe
import com.digiinn360.netlab.core.network.lan.LanScanRepository
import com.digiinn360.netlab.core.network.lan.LanScanRepositoryImpl
import com.digiinn360.netlab.core.network.net.NetworkBinder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LanModule {
    @Provides
    @Singleton
    fun provideIcmpProbe(): IcmpProbe = IcmpenguinIcmpProbe()

    @Provides
    @Singleton
    fun provideLanScanRepository(
        icmpProbe: IcmpProbe,
        binder: NetworkBinder,
    ): LanScanRepository =
        LanScanRepositoryImpl(
            icmpProbe = icmpProbe,
            macResolver = ArpFileMacResolver(),
            binder = binder,
        )

    @Provides
    @Singleton
    fun provideLanScanUseCase(repository: LanScanRepository): LanScanUseCase = LanScanUseCase(repository)
}
