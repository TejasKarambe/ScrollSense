package com.scrollsense.app.core.system

import android.os.Build
import com.scrollsense.app.BuildConfig
import com.scrollsense.app.domain.model.AppSystemInfo
import javax.inject.Inject

interface SystemInfoProvider {
    fun getSystemInfo(): AppSystemInfo
}

class AndroidSystemInfoProvider @Inject constructor() : SystemInfoProvider {
    override fun getSystemInfo(): AppSystemInfo {
        return AppSystemInfo(
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        )
    }
}
