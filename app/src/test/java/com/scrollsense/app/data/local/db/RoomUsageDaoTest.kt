package com.scrollsense.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scrollsense.app.data.repository.RoomUsageRepository
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.util.DateProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomUsageDaoTest {

    private lateinit var database: ScrollSenseDatabase
    private lateinit var repository: RoomUsageRepository

    private val fixedDate = LocalDate.of(2026, 12, 17)
    private val fixedZone = ZoneOffset.UTC

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ScrollSenseDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        repository = RoomUsageRepository(
            usageDao = database.usageDao(),
            dateProvider = object : DateProvider {
                override fun currentLocalDate() = fixedDate
                override fun currentTimeMillis() = 1_000_000L
                override fun currentZoneId() = fixedZone
            },
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `records counts and measured session duration in room transactions`() = runTest {
        val dayStartMillis = fixedDate.atStartOfDay(fixedZone).toInstant().toEpochMilli() + 60_000L
        val sessionId = repository.recordTransition(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            localDate = fixedDate.toString(),
            timestampMillis = dayStartMillis,
            activeSessionId = null,
        )
        val sameSessionId = repository.recordTransition(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            localDate = fixedDate.toString(),
            timestampMillis = dayStartMillis + 45_000L,
            activeSessionId = sessionId,
        )
        assertEquals(sessionId, sameSessionId)
        repository.closeSession(sessionId, dayStartMillis + 60_000L)

        assertEquals(2, repository.observeDailyTotal(fixedDate.toString()).first())
        val byPlatform = repository.observeDailyCountsByPlatform(fixedDate.toString()).first()
        assertEquals(2, byPlatform[SupportedPlatform.INSTAGRAM])
        assertEquals(60_000L, repository.observeMeasuredSessionDurationMillis(fixedDate).first())

        val exportedJson = repository.exportLocalUsageJson()
        assertTrue(exportedJson.contains("videoCounts"))
        assertTrue(exportedJson.contains("trackingSessions"))
        assertTrue(exportedJson.contains(SupportedPlatform.INSTAGRAM.packageName))
    }
}
