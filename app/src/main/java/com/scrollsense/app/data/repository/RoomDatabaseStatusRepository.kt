package com.scrollsense.app.data.repository

import com.scrollsense.app.data.local.db.AppMetadataDao
import com.scrollsense.app.data.local.db.AppMetadataEntity
import com.scrollsense.app.data.local.db.DATABASE_NAME
import com.scrollsense.app.data.local.db.SCHEMA_VERSION
import com.scrollsense.app.data.local.db.ScrollSenseDatabase
import com.scrollsense.app.di.IoDispatcher
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.repository.DatabaseStatusRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RoomDatabaseStatusRepository @Inject constructor(
    private val database: ScrollSenseDatabase,
    private val appMetadataDao: AppMetadataDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : DatabaseStatusRepository {

    override suspend fun initializeAndVerify(): DatabaseInitStatus {
        return withContext(ioDispatcher) {
            try {
                database.openHelper.writableDatabase
                val existing = appMetadataDao.getMetadata()
                if (existing == null || existing.schemaVersion != SCHEMA_VERSION) {
                    appMetadataDao.upsert(
                        AppMetadataEntity(
                            schemaVersion = SCHEMA_VERSION,
                            initializedAtMillis = System.currentTimeMillis(),
                        )
                    )
                }
                val verified = appMetadataDao.getMetadata()
                if (verified != null) {
                    DatabaseInitStatus.Initialized(
                        schemaVersion = verified.schemaVersion,
                        databaseName = DATABASE_NAME,
                    )
                } else {
                    DatabaseInitStatus.Failed("Metadata row could not be verified.")
                }
            } catch (exception: Exception) {
                DatabaseInitStatus.Failed(
                    exception.message ?: "Unable to initialize Room database."
                )
            }
        }
    }
}
