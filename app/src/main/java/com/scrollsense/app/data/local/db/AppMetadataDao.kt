package com.scrollsense.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AppMetadataDao {
    @Query("SELECT * FROM app_metadata WHERE id = :id LIMIT 1")
    suspend fun getMetadata(id: Int = AppMetadataEntity.SINGLETON_ID): AppMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(metadata: AppMetadataEntity)
}
