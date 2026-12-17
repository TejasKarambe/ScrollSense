package com.scrollsense.app.tracking.inspector

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.tracking.ScrollSenseAccessibilityService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugAccessibilityInspectorBridgeTest {

    @Test
    fun `records events chronologically clears buffer and scrubs developer text when disabled`() {
        val bridge = DebugAccessibilityInspectorBridge()
        bridge.setDeveloperTextModeEnabled(true)

        val event1 = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
            packageName = "com.instagram.android"
            className = "com.instagram.mainactivity.InstagramMainActivity"
            eventTime = 1_000L
        }
        val root1 = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
            text = "Temporary text"
        }
        bridge.onAccessibilityEvent(event1) { root1 }

        val event2 = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            packageName = "com.instagram.android"
            className = "androidx.recyclerview.widget.RecyclerView"
            fromIndex = 0
            toIndex = 1
            itemCount = 10
            eventTime = 2_000L
        }
        bridge.onAccessibilityEvent(event2) { null }

        val captured = bridge.events.value
        assertEquals(2, captured.size)
        assertEquals(1L, captured[0].sequenceNumber)
        assertEquals(2L, captured[1].sequenceNumber)
        assertTrue(captured[0].rootAvailable)
        assertEquals("Temporary text", captured[0].rootNode?.developerText)
        assertEquals(1, captured[1].toIndex)

        // Turning off developer text scrubs buffered raw text immediately
        bridge.setDeveloperTextModeEnabled(false)
        assertNull(bridge.events.value[0].rootNode?.developerText)

        bridge.clearEvents()
        assertTrue(bridge.events.value.isEmpty())
    }

    @Test
    fun `service forwards only instagram target events to inspector bridge`() {
        val service = Robolectric.buildService(ScrollSenseAccessibilityService::class.java).get()
        val bridge = DebugAccessibilityInspectorBridge()
        service.inspectorBridge = bridge
        service.preferencesRepository = object : PreferencesRepository {
            override val preferences: Flow<UserPreferences> = MutableStateFlow(UserPreferences())
            override suspend fun setOnboardingCompleted(completed: Boolean) {}
            override suspend fun setPlatformSelected(platform: SupportedPlatform, selected: Boolean) {}
            override suspend fun setDailyLimit(limit: Int) {}
            override suspend fun setAcceptedDisclosureVersion(version: Int) {}
            override suspend fun setThemeMode(themeMode: ThemeMode) {}
            override suspend fun setFloatingCounterEnabled(enabled: Boolean) {}
        }
        service.permissionManager = object : PermissionManager {
            override val isAccessibilityEnabledFlow: StateFlow<Boolean> = MutableStateFlow(true)
            override fun isAccessibilityEnabled() = true
            override fun openAccessibilitySettings() = true
            override fun refreshPermissionStatus() {}
        }

        // Ignored package
        val youtubeEvent = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
            packageName = SupportedPlatform.YOUTUBE.packageName
        }
        service.onAccessibilityEvent(youtubeEvent)
        assertTrue(bridge.events.value.isEmpty())

        // Ignored event type for Instagram
        val clickEvent = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_CLICKED).apply {
            packageName = SupportedPlatform.INSTAGRAM.packageName
        }
        service.onAccessibilityEvent(clickEvent)
        assertTrue(bridge.events.value.isEmpty())

        // Accepted Instagram scroll event
        val instaScroll = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            packageName = SupportedPlatform.INSTAGRAM.packageName
            className = "androidx.viewpager2.widget.ViewPager2"
            fromIndex = 1
            toIndex = 2
            itemCount = 20
        }
        service.onAccessibilityEvent(instaScroll)
        assertEquals(1, bridge.events.value.size)
        assertEquals("TYPE_VIEW_SCROLLED", bridge.events.value[0].eventTypeName)
    }
}
