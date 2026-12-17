package com.scrollsense.app.blocking

import android.os.SystemClock
import javax.inject.Inject

interface ElapsedTimeProvider {
    fun elapsedRealtime(): Long
}

class SystemElapsedTimeProvider @Inject constructor() : ElapsedTimeProvider {
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
}
