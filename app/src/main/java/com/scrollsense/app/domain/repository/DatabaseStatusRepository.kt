package com.scrollsense.app.domain.repository

import com.scrollsense.app.domain.model.DatabaseInitStatus

interface DatabaseStatusRepository {
    suspend fun initializeAndVerify(): DatabaseInitStatus
}
