package com.scrollsense.app.overlay

import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface OverlayPermissionChecker {
    fun canDrawOverlays(): Boolean
}

class AndroidOverlayPermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) : OverlayPermissionChecker {
    override fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)
}
