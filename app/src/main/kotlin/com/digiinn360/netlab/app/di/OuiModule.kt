package com.digiinn360.netlab.app.di

import com.digiinn360.netlab.core.domain.OuiLookupUseCase
import com.digiinn360.netlab.core.network.lan.OuiDatabase
import com.digiinn360.netlab.core.network.oui.OuiRegistry
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object OuiModule {
    /** The bundled IEEE registry, shared with the LAN Scanner and Wi-Fi Scanner vendor lookups. */
    @Provides
    fun provideOuiRegistry(): OuiRegistry = OuiDatabase

    @Provides
    fun provideOuiLookupUseCase(registry: OuiRegistry): OuiLookupUseCase = OuiLookupUseCase(registry)
}
