package com.scrollsense.app.di

import com.scrollsense.app.blocking.AndroidBlockingManager
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.ElapsedTimeProvider
import com.scrollsense.app.blocking.SystemElapsedTimeProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BlockingModule {

    @Binds
    @Singleton
    abstract fun bindBlockingManager(
        impl: AndroidBlockingManager,
    ): BlockingManager

    @Binds
    @Singleton
    abstract fun bindElapsedTimeProvider(
        impl: SystemElapsedTimeProvider,
    ): ElapsedTimeProvider
}
