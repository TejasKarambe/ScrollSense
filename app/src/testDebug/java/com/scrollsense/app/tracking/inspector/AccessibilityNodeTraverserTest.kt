package com.scrollsense.app.tracking.inspector

import android.view.accessibility.AccessibilityNodeInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccessibilityNodeTraverserTest {

    @Test
    fun `handles null root safely`() {
        val traverser = AccessibilityNodeTraverser()
        val result = traverser.traverseAndRecycleRoot(null, allowDeveloperText = false)

        assertNull(result.root)
        assertEquals(0, result.totalNodesCaptured)
        assertFalse(result.truncatedByLimits)
        assertTrue(result.resourceIds.isEmpty())
    }

    @Test
    fun `redacts text by default and always redacts password nodes`() {
        val root = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
            viewIdResourceName = "com.instagram.android:id/root_container"
        }
        val captionNode = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.TextView"
            viewIdResourceName = "com.instagram.android:id/caption"
            text = "Private user caption"
            contentDescription = "Caption container"
        }
        val passwordNode = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.EditText"
            isPassword = true
            text = "superSecret123"
            contentDescription = "Password box"
        }

        shadowOf(root).addChild(captionNode)
        shadowOf(root).addChild(passwordNode)

        val traverser = AccessibilityNodeTraverser()

        // Default mode: text redacted
        val defaultResult = traverser.traverseAndRecycleRoot(root, allowDeveloperText = false)
        assertEquals(3, defaultResult.totalNodesCaptured)
        val defaultCaption = defaultResult.root!!.children[0]
        assertEquals("[REDACTED (20 chars)]", defaultCaption.textSummary)
        assertNull(defaultCaption.developerText)
        assertEquals("Caption container", defaultCaption.contentDescription)

        val defaultPassword = defaultResult.root.children[1]
        assertEquals(AccessibilityNodeTraverser.REDACTED_PASSWORD, defaultPassword.textSummary)
        assertEquals(AccessibilityNodeTraverser.REDACTED_PASSWORD, defaultPassword.contentDescription)
        assertNull(defaultPassword.developerText)

        // Developer text mode: reveals non-password text, keeps password redacted
        val devResult = traverser.traverseAndRecycleRoot(root, allowDeveloperText = true)
        val devCaption = devResult.root!!.children[0]
        assertEquals("Private user caption", devCaption.developerText)
        val devPassword = devResult.root.children[1]
        assertNull(devPassword.developerText)
        assertEquals(AccessibilityNodeTraverser.REDACTED_PASSWORD, devPassword.textSummary)
    }

    @Test
    fun `enforces max depth and max node limits and protects against cycles`() {
        val root = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.LinearLayout"
            isScrollable = true
        }
        val child1 = AccessibilityNodeInfo.obtain().apply {
            className = "androidx.viewpager2.widget.ViewPager2"
            isScrollable = true
            viewIdResourceName = "com.instagram.android:id/clips_viewer_pager"
        }
        val child2 = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.TextView"
        }
        val child3 = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.ImageView"
        }

        shadowOf(root).addChild(child1)
        shadowOf(child1).addChild(child2)
        shadowOf(child2).addChild(child3)
        // Add cycle back to root
        shadowOf(child1).addChild(root)

        val depthLimited = AccessibilityNodeTraverser(maxDepth = 1, maxNodes = 50)
            .traverseAndRecycleRoot(root, allowDeveloperText = false)
        assertTrue(depthLimited.truncatedByLimits)
        assertEquals(2, depthLimited.totalNodesCaptured)
        assertEquals(2, depthLimited.scrollableNodesCount)
        assertTrue("com.instagram.android:id/clips_viewer_pager" in depthLimited.resourceIds)

        val nodeLimited = AccessibilityNodeTraverser(maxDepth = 10, maxNodes = 3)
            .traverseAndRecycleRoot(root, allowDeveloperText = false)
        assertTrue(nodeLimited.truncatedByLimits)
        assertEquals(3, nodeLimited.totalNodesCaptured)
    }
}
