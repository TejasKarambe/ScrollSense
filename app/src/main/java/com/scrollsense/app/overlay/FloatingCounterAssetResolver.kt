package com.scrollsense.app.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException

object FloatingCounterAssetResolver {

    const val TIER_LOW_MAX = 29
    const val TIER_MEDIUM_MAX = 49
    const val TIER_HIGH_MAX = 69

    fun assetFileNameForCount(totalCount: Int): String {
        val safeCount = totalCount.coerceAtLeast(0)
        return when {
            safeCount <= TIER_LOW_MAX -> "9840.jpg"
            safeCount <= TIER_MEDIUM_MAX -> "9841.jpg"
            safeCount <= TIER_HIGH_MAX -> "9842.jpg"
            else -> "9843.jpg"
        }
    }

    fun loadDownsampledAssetBitmap(
        context: Context,
        fileName: String,
        targetSizePx: Int,
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(fileName).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val sampleSize = calculateInSampleSize(
                width = bounds.outWidth,
                height = bounds.outHeight,
                reqWidth = targetSizePx,
                reqHeight = targetSizePx,
            )
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.assets.open(fileName).use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
