package com.scrollsense.app.data.repository

import com.scrollsense.app.data.local.db.UsageDao
import com.scrollsense.app.di.IoDispatcher
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.repository.VideoCountRecord
import com.scrollsense.app.domain.util.DateProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

class RoomUsageRepository @Inject constructor(
    private val usageDao: UsageDao,
    private val dateProvider: DateProvider,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : UsageRepository {

    override suspend fun recordTransition(
        packageName: String,
        localDate: String,
        timestampMillis: Long,
        activeSessionId: Long?,
    ): Long = withContext(ioDispatcher) {
        usageDao.recordTransitionInSession(
            packageName = packageName,
            localDate = localDate,
            timestamp = timestampMillis,
            activeSessionId = activeSessionId,
        )
    }

    override suspend fun closeSession(sessionId: Long, endTimeMillis: Long) {
        withContext(ioDispatcher) {
            usageDao.updateSessionEndTime(sessionId, endTimeMillis)
        }
    }

    override fun observeDailyTotal(localDate: String): Flow<Int> {
        return usageDao.observeDailyTotal(localDate)
    }

    override fun observeDailyCountsByPlatform(localDate: String): Flow<Map<SupportedPlatform, Int>> {
        return usageDao.observeDailyCountsByPackage(localDate).map { tuples ->
            tuples.mapNotNull { tuple ->
                val platform = SupportedPlatform.entries.firstOrNull { it.packageName == tuple.packageName }
                platform?.let { it to tuple.total }
            }.toMap()
        }
    }

    override fun observePackageTotalsBetween(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<Map<SupportedPlatform, Int>> {
        return usageDao.observePackageTotalsBetween(startDate.toString(), endDate.toString()).map { tuples ->
            tuples.mapNotNull { tuple ->
                val platform = SupportedPlatform.entries.firstOrNull { it.packageName == tuple.packageName }
                platform?.let { it to tuple.total }
            }.toMap()
        }
    }

    override fun observeDailyTotalsBetween(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<Map<LocalDate, Int>> {
        return usageDao.observeDailyTotalsBetween(startDate.toString(), endDate.toString()).map { tuples ->
            tuples.mapNotNull { tuple ->
                runCatching { LocalDate.parse(tuple.localDate) to tuple.total }.getOrNull()
            }.toMap()
        }
    }

    override fun observeEventsForDate(localDate: LocalDate): Flow<List<VideoCountRecord>> {
        return usageDao.observeEventsForDate(localDate.toString()).map { entities ->
            entities.map { entity ->
                VideoCountRecord(
                    id = entity.id,
                    packageName = entity.packageName,
                    localDate = entity.localDate,
                    timestamp = entity.timestamp,
                )
            }
        }
    }

    override fun observeAllDailyTotals(): Flow<Map<LocalDate, Int>> {
        return usageDao.observeAllDailyTotals().map { tuples ->
            tuples.mapNotNull { tuple ->
                runCatching { LocalDate.parse(tuple.localDate) to tuple.total }.getOrNull()
            }.toMap()
        }
    }

    override fun observeTrackedDates(): Flow<Set<LocalDate>> {
        return combine(
            usageDao.observeAllDailyTotals(),
            usageDao.observeAllSessions(),
        ) { dailyTotals, sessions ->
            val zone = dateProvider.currentZoneId()
            val fromCounts = dailyTotals.mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }
            val fromSessions = sessions.map { session ->
                Instant.ofEpochMilli(session.startTime).atZone(zone).toLocalDate()
            }
            (fromCounts + fromSessions).toSet()
        }
    }

    override fun observeMeasuredSessionDurationMillis(localDate: LocalDate): Flow<Long> {
        val zone = dateProvider.currentZoneId()
        val startMillis = localDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = localDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        return usageDao.observeMeasuredSessionDurationMillis(startMillis, endMillis)
    }

    override suspend fun exportLocalUsageJson(): String = withContext(ioDispatcher) {
        val counts = usageDao.getAllCountsSnapshot()
        val sessions = usageDao.getAllSessionsSnapshot()

        val root = JSONObject().apply {
            put("exportedAtMillis", dateProvider.currentTimeMillis())
            put("schemaVersion", 2)
            put("videoCounts", JSONArray().apply {
                counts.forEach { count ->
                    put(JSONObject().apply {
                        put("id", count.id)
                        put("packageName", count.packageName)
                        put("localDate", count.localDate)
                        put("timestamp", count.timestamp)
                    })
                }
            })
            put("trackingSessions", JSONArray().apply {
                sessions.forEach { session ->
                    put(JSONObject().apply {
                        put("id", session.id)
                        put("packageName", session.packageName)
                        put("startTime", session.startTime)
                        put("endTime", session.endTime)
                    })
                }
            })
        }
        root.toString(2)
    }
}
