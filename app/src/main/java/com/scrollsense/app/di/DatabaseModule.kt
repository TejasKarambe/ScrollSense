package com.scrollsense.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.scrollsense.app.data.local.db.AppMetadataDao
import com.scrollsense.app.data.local.db.DATABASE_NAME
import com.scrollsense.app.data.local.db.ScrollSenseDatabase
import com.scrollsense.app.data.local.db.UsageDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `video_counts` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `package_name` TEXT NOT NULL,
                    `local_date` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_counts_local_date` ON `video_counts` (`local_date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_counts_local_date_package_name` ON `video_counts` (`local_date`, `package_name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_counts_timestamp` ON `video_counts` (`timestamp`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `tracking_sessions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `package_name` TEXT NOT NULL,
                    `start_time` INTEGER NOT NULL,
                    `end_time` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracking_sessions_package_name` ON `tracking_sessions` (`package_name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracking_sessions_start_time` ON `tracking_sessions` (`start_time`)")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ScrollSenseDatabase {
        return Room.databaseBuilder(
            context,
            ScrollSenseDatabase::class.java,
            DATABASE_NAME,
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    @Provides
    fun provideAppMetadataDao(database: ScrollSenseDatabase): AppMetadataDao = database.appMetadataDao()

    @Provides
    fun provideUsageDao(database: ScrollSenseDatabase): UsageDao = database.usageDao()
}
