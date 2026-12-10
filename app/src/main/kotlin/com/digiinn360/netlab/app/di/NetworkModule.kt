package com.digiinn360.netlab.app.di

import android.content.Context
import android.net.ConnectivityManager
import com.digiinn360.netlab.app.platform.AndroidNetworkBinder
import com.digiinn360.netlab.app.platform.ConnectivityObserver
import com.digiinn360.netlab.app.platform.NetworkStatusProvider
import com.digiinn360.netlab.core.network.net.NetworkBinder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideConnectivityManager(
        @ApplicationContext context: Context,
    ): ConnectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @Provides
    @Singleton
    fun provideNetworkBinder(connectivityManager: ConnectivityManager): NetworkBinder = AndroidNetworkBinder(connectivityManager)

    @Provides
    @Singleton
    fun provideConnectivityObserver(connectivityManager: ConnectivityManager): ConnectivityObserver = ConnectivityObserver(connectivityManager)

    @Provides
    @Singleton
    fun provideNetworkStatusProvider(observer: ConnectivityObserver): NetworkStatusProvider = observer
}
