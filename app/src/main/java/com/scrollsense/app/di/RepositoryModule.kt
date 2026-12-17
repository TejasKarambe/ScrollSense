package com.scrollsense.app.di

import com.scrollsense.app.core.permission.AndroidPermissionManager
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.core.system.AndroidInstalledAppsChecker
import com.scrollsense.app.core.system.AndroidSystemInfoProvider
import com.scrollsense.app.core.system.InstalledAppsChecker
import com.scrollsense.app.core.system.SystemInfoProvider
import com.scrollsense.app.data.repository.DataStorePreferencesRepository
import com.scrollsense.app.data.repository.RoomDatabaseStatusRepository
import com.scrollsense.app.data.repository.RoomUsageRepository
import com.scrollsense.app.domain.repository.DatabaseStatusRepository
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.domain.util.SystemDateProvider
import com.scrollsense.app.notifications.AndroidNotificationStatusChecker
import com.scrollsense.app.notifications.NotificationStatusChecker
import com.scrollsense.app.overlay.AndroidOverlayPermissionChecker
import com.scrollsense.app.overlay.OverlayPermissionChecker
import com.scrollsense.app.tracking.AccessibilityStatusChecker
import com.scrollsense.app.tracking.AndroidAccessibilityStatusChecker
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindDatabaseStatusRepository(
        impl: RoomDatabaseStatusRepository,
    ): DatabaseStatusRepository

    @Binds
    @Singleton
    abstract fun bindUsageRepository(
        impl: RoomUsageRepository,
    ): UsageRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(
        impl: DataStorePreferencesRepository,
    ): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindDateProvider(
        impl: SystemDateProvider,
    ): DateProvider

    @Binds
    @Singleton
    abstract fun bindSystemInfoProvider(
        impl: AndroidSystemInfoProvider,
    ): SystemInfoProvider

    @Binds
    @Singleton
    abstract fun bindInstalledAppsChecker(
        impl: AndroidInstalledAppsChecker,
    ): InstalledAppsChecker

    @Binds
    @Singleton
    abstract fun bindPermissionManager(
        impl: AndroidPermissionManager,
    ): PermissionManager

    @Binds
    @Singleton
    abstract fun bindAccessibilityStatusChecker(
        impl: AndroidAccessibilityStatusChecker,
    ): AccessibilityStatusChecker

    @Binds
    @Singleton
    abstract fun bindOverlayPermissionChecker(
        impl: AndroidOverlayPermissionChecker,
    ): OverlayPermissionChecker

    @Binds
    @Singleton
    abstract fun bindNotificationStatusChecker(
        impl: AndroidNotificationStatusChecker,
    ): NotificationStatusChecker
}
