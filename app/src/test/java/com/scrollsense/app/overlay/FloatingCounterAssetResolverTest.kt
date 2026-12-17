package com.scrollsense.app.overlay

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FloatingCounterAssetResolverTest {

    @Test
    fun `maps reel count ranges to expected popup asset filenames`() {
        assertEquals("9840.jpg", FloatingCounterAssetResolver.assetFileNameForCount(0))
        assertEquals("9840.jpg", FloatingCounterAssetResolver.assetFileNameForCount(29))

        assertEquals("9841.jpg", FloatingCounterAssetResolver.assetFileNameForCount(30))
        assertEquals("9841.jpg", FloatingCounterAssetResolver.assetFileNameForCount(49))

        assertEquals("9842.jpg", FloatingCounterAssetResolver.assetFileNameForCount(50))
        assertEquals("9842.jpg", FloatingCounterAssetResolver.assetFileNameForCount(69))

        assertEquals("9843.jpg", FloatingCounterAssetResolver.assetFileNameForCount(70))
        assertEquals("9843.jpg", FloatingCounterAssetResolver.assetFileNameForCount(250))
    }

    @Test
    fun `loads all four popup tier images from app assets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        listOf("9840.jpg", "9841.jpg", "9842.jpg", "9843.jpg").forEach { fileName ->
            val bitmap = FloatingCounterAssetResolver.loadDownsampledAssetBitmap(
                context = context,
                fileName = fileName,
                targetSizePx = 72,
            )
            assertNotNull("Expected $fileName to load from assets", bitmap)
        }
    }
}
