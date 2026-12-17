package com.scrollsense.app.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PackageCountTuple(
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "total")
    val total: Int,
)

data class DailyCountTuple(
    @ColumnInfo(name = "local_date")
    val localDate: String,
    @ColumnInfo(name = "total")
    val total: Int,
)

@Dao
interface UsageDao {

    @Insert
    suspend fun insertVideoCount(entity: VideoCountEntity): Long

    @Insert
    suspend fun insertSession(entity: TrackingSessionEntity): Long

    @Query("SELECT * FROM tracking_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): TrackingSessionEntity?

    @Query("UPDATE tracking_sessions SET end_time = :endTime WHERE id = :sessionId AND :endTime >= start_time")
    suspend fun updateSessionEndTime(sessionId: Long, endTime: Long)

    @Transaction
    suspend fun recordTransitionInSession(
        packageName: String,
        localDate: String,
        timestamp: Long,
        activeSessionId: Long?,
    ): Long {
        insertVideoCount(
            VideoCountEntity(
                packageName = packageName,
                localDate = localDate,
                timestamp = timestamp,
            )
        )
        if (activeSessionId != null) {
            val existing = getSessionById(activeSessionId)
            if (existing != null && existing.packageName == packageName) {
                updateSessionEndTime(activeSessionId, timestamp)
                return activeSessionId
            }
        }
        return insertSession(
            TrackingSessionEntity(
                packageName = packageName,
                startTime = timestamp,
                endTime = timestamp,
            )
        )
    }

    @Query("SELECT COUNT(*) FROM video_counts WHERE local_date = :localDate")
    fun observeDailyTotal(localDate: String): Flow<Int>

    @Query(
        "SELECT package_name, COUNT(*) AS total FROM video_counts " +
            "WHERE local_date = :localDate GROUP BY package_name"
    )
    fun observeDailyCountsByPackage(localDate: String): Flow<List<PackageCountTuple>>

    @Query(
        "SELECT package_name, COUNT(*) AS total FROM video_counts " +
            "WHERE local_date BETWEEN :startDate AND :endDate GROUP BY package_name"
    )
    fun observePackageTotalsBetween(startDate: String, endDate: String): Flow<List<PackageCountTuple>>

    @Query(
        "SELECT local_date, COUNT(*) AS total FROM video_counts " +
            "WHERE local_date BETWEEN :startDate AND :endDate " +
            "GROUP BY local_date ORDER BY local_date ASC"
    )
    fun observeDailyTotalsBetween(startDate: String, endDate: String): Flow<List<DailyCountTuple>>

    @Query("SELECT * FROM video_counts WHERE local_date = :localDate ORDER BY timestamp ASC")
    fun observeEventsForDate(localDate: String): Flow<List<VideoCountEntity>>

    @Query(
        "SELECT local_date, COUNT(*) AS total FROM video_counts " +
            "GROUP BY local_date ORDER BY local_date ASC"
    )
    fun observeAllDailyTotals(): Flow<List<DailyCountTuple>>

    @Query(
        "SELECT COALESCE(SUM(MAX(0, end_time - start_time)), 0) FROM tracking_sessions " +
            "WHERE start_time BETWEEN :startMillis AND :endMillis"
    )
    fun observeMeasuredSessionDurationMillis(startMillis: Long, endMillis: Long): Flow<Long>

    @Query("SELECT * FROM tracking_sessions ORDER BY start_time ASC")
    fun observeAllSessions(): Flow<List<TrackingSessionEntity>>

    @Query("SELECT * FROM video_counts ORDER BY timestamp ASC")
    suspend fun getAllCountsSnapshot(): List<VideoCountEntity>

    @Query("SELECT * FROM tracking_sessions ORDER BY start_time ASC")
    suspend fun getAllSessionsSnapshot(): List<TrackingSessionEntity>
}
