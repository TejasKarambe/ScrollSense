package com.scrollsense.app.di

import com.scrollsense.app.notifications.AndroidWellbeingNotificationManager
import com.scrollsense.app.notifications.WellbeingNotificationManager
import com.scrollsense.app.tracking.adapters.FacebookDetectionAdapter
import com.scrollsense.app.tracking.adapters.InstagramDetectionAdapter
import com.scrollsense.app.tracking.adapters.PlatformDetectionAdapter
import com.scrollsense.app.tracking.adapters.SnapchatDetectionAdapter
import com.scrollsense.app.tracking.adapters.YouTubeDetectionAdapter
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TrackingModule {

    @Provides
    @IntoSet
    fun provideInstagramAdapter(): PlatformDetectionAdapter = InstagramDetectionAdapter()

    @Provides
    @IntoSet
    fun provideYouTubeAdapter(): PlatformDetectionAdapter = YouTubeDetectionAdapter()

    @Provides
    @IntoSet
    fun provideFacebookAdapter(): PlatformDetectionAdapter = FacebookDetectionAdapter()

    @Provides
    @IntoSet
    fun provideSnapchatAdapter(): PlatformDetectionAdapter = SnapchatDetectionAdapter()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationModule {

    @Binds
    @Singleton
    abstract fun bindWellbeingNotificationManager(
        impl: AndroidWellbeingNotificationManager,
    ): WellbeingNotificationManager
}
