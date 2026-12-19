package com.vivid.irlbroadcaster

import com.vivid.BuildConfig
import com.vivid.feature.streaming.destinations.DataStoreFacebookSessionStore
import com.vivid.feature.streaming.destinations.DataStoreRtmpDestinationCredentialsStore
import com.vivid.feature.streaming.destinations.FacebookAppConfig
import com.vivid.feature.streaming.destinations.FacebookLiveApi
import com.vivid.feature.streaming.destinations.FacebookSessionStore
import com.vivid.feature.streaming.destinations.KtorFacebookLiveApi
import com.vivid.feature.streaming.destinations.RtmpDestinationCredentialsStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DestinationsBindingModule {

    @Binds
    @Singleton
    abstract fun bindFacebookLiveApi(
        impl: KtorFacebookLiveApi,
    ): FacebookLiveApi

    @Binds
    @Singleton
    abstract fun bindFacebookSessionStore(
        impl: DataStoreFacebookSessionStore,
    ): FacebookSessionStore

    @Binds
    @Singleton
    abstract fun bindRtmpDestinationCredentialsStore(
        impl: DataStoreRtmpDestinationCredentialsStore,
    ): RtmpDestinationCredentialsStore
}

@Module
@InstallIn(SingletonComponent::class)
object DestinationsConfigModule {

    @Provides
    @Singleton
    fun provideFacebookAppConfig(): FacebookAppConfig =
        FacebookAppConfig(appId = BuildConfig.FACEBOOK_APP_ID)
}
