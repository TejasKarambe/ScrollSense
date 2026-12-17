package com.scrollsense.app.core.system

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.scrollsense.app.domain.model.SupportedPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface InstalledAppsChecker {
    fun getInstalledPlatforms(): Set<SupportedPlatform>
    fun isPackageInstalled(packageName: String): Boolean
}

class AndroidInstalledAppsChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) : InstalledAppsChecker {

    override fun getInstalledPlatforms(): Set<SupportedPlatform> {
        return SupportedPlatform.entries.filterTo(mutableSetOf()) { platform ->
            isPackageInstalled(platform.packageName)
        }
    }

    override fun isPackageInstalled(packageName: String): Boolean {
        val packageManager = context.packageManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
