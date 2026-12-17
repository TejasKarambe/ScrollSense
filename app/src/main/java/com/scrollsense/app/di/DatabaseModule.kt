package com.scrollsense.app.di

import android.content.Context
import androidx.room.Room
import com.scrollsense.app.data.local.db.AppMetadataDao
import com.scrollsense.app.data.local.db.DATABASE_NAME
import com.scrollsense.app.data.local.db.ScrollSenseDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ScrollSenseDatabase {
        return Room.databaseBuilder(
            context,
            ScrollSenseDatabase::class.java,
            DATABASE_NAME,
        ).build()
    }

    @Provides
    fun provideAppMetadataDao(database: ScrollSenseDatabase): AppMetadataDao = database.appMetadataDao()
}
