package com.scrollsense.app.domain.util

import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

interface DateProvider {
    fun currentLocalDate(): LocalDate
    fun currentTimeMillis(): Long
    fun currentZoneId(): ZoneId
}

class SystemDateProvider @Inject constructor() : DateProvider {
    override fun currentLocalDate(): LocalDate = LocalDate.now()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun currentZoneId(): ZoneId = ZoneId.systemDefault()
}
