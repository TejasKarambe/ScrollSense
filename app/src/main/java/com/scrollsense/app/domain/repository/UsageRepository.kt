package com.scrollsense.app.domain.repository

import com.scrollsense.app.domain.model.SupportedPlatform
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class VideoCountRecord(
    val id: Long,
    val packageName: String,
    val localDate: String,
    val timestamp: Long,
)

interface UsageRepository {
    suspend fun recordTransition(
        packageName: String,
        localDate: String,
        timestampMillis: Long,
        activeSessionId: Long?,
    ): Long

    suspend fun closeSession(sessionId: Long, endTimeMillis: Long)
    fun observeDailyTotal(localDate: String): Flow<Int>
    fun observeDailyCountsByPlatform(localDate: String): Flow<Map<SupportedPlatform, Int>>
    fun observePackageTotalsBetween(startDate: LocalDate, endDate: LocalDate): Flow<Map<SupportedPlatform, Int>>
    fun observeDailyTotalsBetween(startDate: LocalDate, endDate: LocalDate): Flow<Map<LocalDate, Int>>
    fun observeEventsForDate(localDate: LocalDate): Flow<List<VideoCountRecord>>
    fun observeAllDailyTotals(): Flow<Map<LocalDate, Int>>
    fun observeTrackedDates(): Flow<Set<LocalDate>>
    fun observeMeasuredSessionDurationMillis(localDate: LocalDate): Flow<Long>
    suspend fun exportLocalUsageJson(): String
}
