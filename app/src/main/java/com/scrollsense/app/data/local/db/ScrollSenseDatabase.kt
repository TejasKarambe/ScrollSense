package com.scrollsense.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AppMetadataEntity::class],
    version = SCHEMA_VERSION,
    exportSchema = true,
)
abstract class ScrollSenseDatabase : RoomDatabase() {
    abstract fun appMetadataDao(): AppMetadataDao
}

const val SCHEMA_VERSION = 1
const val DATABASE_NAME = "scrollsense.db"
