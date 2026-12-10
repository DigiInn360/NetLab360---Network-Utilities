package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.SubnetCalculatorUseCase
import com.digiinn360.netlab.core.network.subnet.SubnetCalculatorRepository
import com.digiinn360.netlab.core.network.subnet.SubnetCalculatorRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SubnetCalculatorModule {
    @Provides
    @Singleton
    fun provideSubnetCalculatorRepository(): SubnetCalculatorRepository = SubnetCalculatorRepositoryImpl()

    @Provides
    @Singleton
    fun provideSubnetCalculatorUseCase(repo: SubnetCalculatorRepository): SubnetCalculatorUseCase = SubnetCalculatorUseCase(repo)
}
