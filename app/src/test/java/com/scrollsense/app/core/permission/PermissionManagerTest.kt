package com.scrollsense.app.core.permission

import android.content.ComponentName
import android.content.Context
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.scrollsense.app.tracking.ScrollSenseAccessibilityService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PermissionManagerTest {

    private lateinit var context: Context
    private lateinit var permissionManager: AndroidPermissionManager
    private lateinit var serviceComponent: ComponentName

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        permissionManager = AndroidPermissionManager(context)
        serviceComponent = ComponentName(context, ScrollSenseAccessibilityService::class.java)
    }

    @Test
    fun `detects permission grant, no-grant return, and later disable`() {
        // Initially disabled
        assertFalse(permissionManager.isAccessibilityEnabled())
        assertFalse(permissionManager.isAccessibilityEnabledFlow.value)

        // Returning without granting keeps disabled
        permissionManager.refreshPermissionStatus()
        assertFalse(permissionManager.isAccessibilityEnabledFlow.value)

        // Granting permission via Android Settings
        Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            serviceComponent.flattenToShortString(),
        )
        permissionManager.refreshPermissionStatus()
        assertTrue(permissionManager.isAccessibilityEnabled())
        assertTrue(permissionManager.isAccessibilityEnabledFlow.value)

        // Disabling permission later
        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "",
        )
        permissionManager.refreshPermissionStatus()
        assertFalse(permissionManager.isAccessibilityEnabled())
        assertFalse(permissionManager.isAccessibilityEnabledFlow.value)
    }

    @Test
    fun `openAccessibilitySettings launches Android Accessibility Settings intent`() {
        val packageManager = shadowOf(context.packageManager)
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.android.settings"
                name = "com.android.settings.Settings\$AccessibilitySettingsActivity"
            }
        }
        val component = ComponentName(resolveInfo.activityInfo.packageName, resolveInfo.activityInfo.name)
        packageManager.addActivityIfNotPresent(component)
        packageManager.addIntentFilterForActivity(
            component,
            IntentFilter(Settings.ACTION_ACCESSIBILITY_SETTINGS),
        )

        val opened = permissionManager.openAccessibilitySettings()
        assertTrue(opened)

        val startedIntent = shadowOf(context as android.app.Application).nextStartedActivity
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, startedIntent.action)
    }
}
