package com.scrollsense.app.overlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.tracking.engine.TrackingStateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Renders the optional native floating counter bubble using TYPE_ACCESSIBILITY_OVERLAY.
 * Shown exclusively on positively identified short-video screens when not restricted.
 */
@Singleton
class FloatingCounterOverlayManager @Inject constructor(
    private val trackingStateManager: TrackingStateManager,
    private val preferencesRepository: PreferencesRepository,
    private val usageRepository: UsageRepository,
    private val blockingManager: BlockingManager,
    private val dateProvider: DateProvider,
) {
    private var scope: CoroutineScope? = null
    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var tierImageView: ImageView? = null
    private var countTextView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val cachedBitmaps = mutableMapOf<String, Bitmap>()
    private var activeAssetName: String? = null

    private var lastXFraction: Float = 0.80f
    private var lastYFraction: Float = 0.28f

    fun attach(service: AccessibilityService) {
        detach()
        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val overlayScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = overlayScope

        overlayScope.launch {
            val today = dateProvider.currentLocalDate().toString()
            combine(
                trackingStateManager.state,
                preferencesRepository.preferences,
                usageRepository.observeDailyTotal(today),
                blockingManager.evaluationState,
            ) { trackingState, prefs, todayCount, blockingState ->
                Quad(trackingState, prefs, todayCount, blockingState)
            }.collectLatest { (trackingState, prefs, todayCount, blockingState) ->
                lastXFraction = prefs.overlayXFraction
                lastYFraction = prefs.overlayYFraction

                val activePlatform = trackingState.activeTargetPlatform
                val isRestricted = activePlatform != null && blockingState.shouldRestrictPlatform(activePlatform)
                val shouldShow = trackingState.serviceConnected &&
                    prefs.floatingCounterEnabled &&
                    activePlatform != null &&
                    !isRestricted

                if (shouldShow) {
                    showOrUpdate(
                        context = service,
                        todayCount = todayCount,
                    )
                } else {
                    hideOverlay()
                }
            }
        }
    }

    fun onConfigurationChanged(context: Context) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return
        applyFractionPosition(context, params, lastXFraction, lastYFraction)
        runCatching { wm.updateViewLayout(view, params) }
    }

    fun detach() {
        hideOverlay()
        cachedBitmaps.values.forEach { bitmap ->
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
        cachedBitmaps.clear()
        activeAssetName = null
        scope?.cancel()
        scope = null
        windowManager = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOrUpdate(
        context: Context,
        todayCount: Int,
    ) {
        val wm = windowManager ?: return
        if (overlayView == null) {
            val imageSizePx = dp(context, IMAGE_SIZE_DP)
            val cornerRadiusPx = dp(context, 10).toFloat()

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val padH = dp(context, 8)
                val padV = dp(context, 6)
                setPadding(padH, padV, dp(context, 12), padV)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(context, 14).toFloat()
                    setColor(Color.argb(238, 15, 23, 42))
                    setStroke(dp(context, 1), Color.argb(190, 71, 85, 105))
                }
                elevation = dp(context, 4).toFloat()
            }

            val imageView = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(imageSizePx, imageSizePx).apply {
                    marginEnd = dp(context, 8)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                    }
                }
            }

            val label = TextView(context).apply {
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                includeFontPadding = false
            }

            container.addView(imageView)
            container.addView(label)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }

            applyFractionPosition(context, params, lastXFraction, lastYFraction)
            attachDragListener(context, container, params)

            val added = runCatching { wm.addView(container, params) }.isSuccess
            if (!added) return

            overlayView = container
            tierImageView = imageView
            countTextView = label
            layoutParams = params
        }

        val targetAsset = FloatingCounterAssetResolver.assetFileNameForCount(todayCount)
        if (activeAssetName != targetAsset) {
            val bitmap = cachedBitmaps.getOrPut(targetAsset) {
                FloatingCounterAssetResolver.loadDownsampledAssetBitmap(
                    context = context,
                    fileName = targetAsset,
                    targetSizePx = dp(context, IMAGE_SIZE_DP * 2),
                ) ?: return@getOrPut Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            }
            tierImageView?.setImageBitmap(bitmap)
            activeAssetName = targetAsset
        }
        countTextView?.text = todayCount.toString()
    }

    private fun hideOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager?.removeViewImmediate(view) }
        overlayView = null
        tierImageView = null
        countTextView = null
        layoutParams = null
        activeAssetName = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(
        context: Context,
        view: View,
        params: WindowManager.LayoutParams,
    ) {
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f

        view.setOnTouchListener { _, event ->
            val metrics = context.resources.displayMetrics
            val safeMarginX = dp(context, SAFE_HORIZONTAL_MARGIN_DP)
            val safeTop = dp(context, SAFE_TOP_MARGIN_DP)
            val safeBottom = dp(context, SAFE_BOTTOM_MARGIN_DP)
            val maxX = (metrics.widthPixels - view.width - safeMarginX).coerceAtLeast(safeMarginX)
            val maxY = (metrics.heightPixels - view.height - safeBottom).coerceAtLeast(safeTop)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    params.x = (initialX + dx).coerceIn(safeMarginX, maxX)
                    params.y = (initialY + dy).coerceIn(safeTop, maxY)
                    runCatching { windowManager?.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - touchStartX) > 4f || abs(event.rawY - touchStartY) > 4f
                    if (moved) {
                        val spanX = (maxX - safeMarginX).coerceAtLeast(1)
                        val spanY = (maxY - safeTop).coerceAtLeast(1)
                        val xFrac = ((params.x - safeMarginX).toFloat() / spanX.toFloat()).coerceIn(0f, 1f)
                        val yFrac = ((params.y - safeTop).toFloat() / spanY.toFloat()).coerceIn(0f, 1f)
                        lastXFraction = xFrac
                        lastYFraction = yFrac
                        scope?.launch {
                            preferencesRepository.setOverlayPosition(xFrac, yFrac)
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun applyFractionPosition(
        context: Context,
        params: WindowManager.LayoutParams,
        xFraction: Float,
        yFraction: Float,
    ) {
        val metrics = context.resources.displayMetrics
        val minX = dp(context, SAFE_HORIZONTAL_MARGIN_DP)
        val minY = dp(context, SAFE_TOP_MARGIN_DP)
        val maxX = (metrics.widthPixels - dp(context, ESTIMATED_WIDTH_DP) - minX).coerceAtLeast(minX)
        val maxY = (metrics.heightPixels - dp(context, ESTIMATED_HEIGHT_DP) - dp(context, SAFE_BOTTOM_MARGIN_DP))
            .coerceAtLeast(minY)
        params.x = minX + ((maxX - minX) * xFraction.coerceIn(0f, 1f)).toInt()
        params.y = minY + ((maxY - minY) * yFraction.coerceIn(0f, 1f)).toInt()
    }

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private companion object {
        const val IMAGE_SIZE_DP = 36
        const val SAFE_HORIZONTAL_MARGIN_DP = 16
        const val SAFE_TOP_MARGIN_DP = 72
        const val SAFE_BOTTOM_MARGIN_DP = 120
        const val ESTIMATED_WIDTH_DP = 96
        const val ESTIMATED_HEIGHT_DP = 48
    }
}
