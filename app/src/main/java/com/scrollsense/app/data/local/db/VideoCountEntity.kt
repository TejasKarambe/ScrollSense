package com.scrollsense.app.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "video_counts",
    indices = [
        Index(value = ["local_date"]),
        Index(value = ["local_date", "package_name"]),
        Index(value = ["timestamp"]),
    ],
)
data class VideoCountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "local_date")
    val localDate: String,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,
)
