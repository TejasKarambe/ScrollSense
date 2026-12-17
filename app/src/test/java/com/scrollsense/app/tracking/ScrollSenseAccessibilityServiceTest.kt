package com.scrollsense.app.tracking

import com.scrollsense.app.domain.model.SupportedPlatform
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ScrollSenseAccessibilityServiceTest {

    @Test
    fun `resolvePackageNames restricts service to selected packages and uses sentinel when empty`() {
        val selected = ScrollSenseAccessibilityService.resolvePackageNames(
            setOf(SupportedPlatform.INSTAGRAM, SupportedPlatform.YOUTUBE)
        )
        assertArrayEquals(
            arrayOf("com.instagram.android", "com.google.android.youtube"),
            selected,
        )

        val emptySelection = ScrollSenseAccessibilityService.resolvePackageNames(emptySet())
        assertEquals(1, emptySelection.size)
        assertEquals(ScrollSenseAccessibilityService.NO_PACKAGES_SENTINEL, emptySelection[0])
        assertFalse(emptySelection.isEmpty())
    }
}
