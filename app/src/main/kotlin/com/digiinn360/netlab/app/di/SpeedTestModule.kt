package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.SpeedTestUseCase
import com.digiinn360.netlab.core.network.speedtest.OkHttpTransferEngine
import com.digiinn360.netlab.core.network.speedtest.SpeedTestRepository
import com.digiinn360.netlab.core.network.speedtest.SpeedTestRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SpeedTestModule {
    @Provides
    @Singleton
    fun provideSpeedTestRepository(): SpeedTestRepository = SpeedTestRepositoryImpl(OkHttpTransferEngine())

    @Provides
    @Singleton
    fun provideSpeedTestUseCase(repository: SpeedTestRepository): SpeedTestUseCase = SpeedTestUseCase(repository)
}
