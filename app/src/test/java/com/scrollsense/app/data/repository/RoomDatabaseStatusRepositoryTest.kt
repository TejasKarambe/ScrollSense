package com.scrollsense.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scrollsense.app.data.local.db.DATABASE_NAME
import com.scrollsense.app.data.local.db.SCHEMA_VERSION
import com.scrollsense.app.data.local.db.ScrollSenseDatabase
import com.scrollsense.app.domain.model.DatabaseInitStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomDatabaseStatusRepositoryTest {

    private lateinit var database: ScrollSenseDatabase
    private lateinit var repository: RoomDatabaseStatusRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ScrollSenseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomDatabaseStatusRepository(
            database = database,
            appMetadataDao = database.appMetadataDao(),
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `initializeAndVerify opens room and persists metadata row`() = runTest {
        val status = repository.initializeAndVerify()

        assertTrue(status is DatabaseInitStatus.Initialized)
        val initialized = status as DatabaseInitStatus.Initialized
        assertEquals(SCHEMA_VERSION, initialized.schemaVersion)
        assertEquals(DATABASE_NAME, initialized.databaseName)

        val stored = database.appMetadataDao().getMetadata()
        assertNotNull(stored)
        assertEquals(SCHEMA_VERSION, stored?.schemaVersion)
    }
}
