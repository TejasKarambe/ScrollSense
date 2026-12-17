package com.scrollsense.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        AppMetadataEntity::class,
        VideoCountEntity::class,
        TrackingSessionEntity::class,
    ],
    version = SCHEMA_VERSION,
    exportSchema = true,
)
abstract class ScrollSenseDatabase : RoomDatabase() {
    abstract fun appMetadataDao(): AppMetadataDao
    abstract fun usageDao(): UsageDao
}

const val SCHEMA_VERSION = 2
const val DATABASE_NAME = "scrollsense.db"
