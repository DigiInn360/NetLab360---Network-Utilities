package com.digiinn360.netlab.app.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.digiinn360.netlab.app.data.WolSavedDeviceDataStore
import com.digiinn360.netlab.app.ui.screens.wol.WolSavedDeviceStore
import com.digiinn360.netlab.core.domain.WakeOnLanUseCase
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.wol.WakeOnLanRepository
import com.digiinn360.netlab.core.network.wol.WakeOnLanRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object WakeOnLanModule {
    @Provides
    @Singleton
    fun provideWakeOnLanRepository(binder: NetworkBinder): WakeOnLanRepository = WakeOnLanRepositoryImpl(binder)

    @Provides
    @Singleton
    fun provideWakeOnLanUseCase(repo: WakeOnLanRepository): WakeOnLanUseCase = WakeOnLanUseCase(repo)

    @Provides
    @Singleton
    fun provideWolSavedDeviceStore(prefs: DataStore<Preferences>): WolSavedDeviceStore = WolSavedDeviceDataStore(prefs)
}
