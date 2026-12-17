package com.scrollsense.app.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface NotificationStatusChecker {
    fun areNotificationsEnabled(): Boolean
}

class AndroidNotificationStatusChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) : NotificationStatusChecker {
    override fun areNotificationsEnabled(): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
