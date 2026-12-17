package com.scrollsense.app.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.scrollsense.app.MainActivity
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.blocking.model.UnlockMode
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

/**
 * Displays a scoped focus restriction overlay via TYPE_ACCESSIBILITY_OVERLAY
 * ONLY on positively identified restricted short-video surfaces.
 *
 * Never blocks Android Settings, disabling the service, or uninstalling the app,
 * and never performs aggressive GLOBAL_ACTION_BACK loops.
 */
@Singleton
class RestrictionOverlayManager @Inject constructor(
    private val trackingStateManager: TrackingStateManager,
    private val blockingManager: BlockingManager,
) {
    private var scope: CoroutineScope? = null
    private var windowManager: WindowManager? = null
    private var overlayRoot: LinearLayout? = null
    private var titleView: TextView? = null
    private var detailView: TextView? = null
    private var secondaryButton: Button? = null

    fun attach(service: AccessibilityService) {
        detach()
        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val overlayScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = overlayScope

        overlayScope.launch {
            combine(
                trackingStateManager.state,
                blockingManager.evaluationState,
            ) { trackingState, blockingState ->
                trackingState to blockingState
            }.collectLatest { (trackingState, blockingState) ->
                val activePlatform = trackingState.activeTargetPlatform
                val shouldShow = trackingState.serviceConnected &&
                    activePlatform != null &&
                    blockingState.shouldRestrictPlatform(activePlatform)

                if (shouldShow) {
                    showOrUpdate(service, blockingState)
                } else {
                    hideOverlay()
                }
            }
        }
    }

    fun detach() {
        hideOverlay()
        scope?.cancel()
        scope = null
        windowManager = null
    }

    private fun showOrUpdate(
        service: AccessibilityService,
        blockingState: BlockingEvaluationState,
    ) {
        val wm = windowManager ?: return
        if (overlayRoot == null) {
            val container = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(242, 11, 17, 32))
                val pad = dp(service, 28)
                setPadding(pad, pad, pad, pad)
            }

            val card = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                val cardPad = dp(service, 24)
                setPadding(cardPad, cardPad, cardPad, cardPad)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(service, 12).toFloat()
                    setColor(Color.rgb(17, 24, 39))
                    setStroke(dp(service, 1), Color.rgb(51, 65, 85))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
            }

            val title = TextView(service).apply {
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                gravity = Gravity.CENTER
            }

            val detail = TextView(service).apply {
                setTextColor(Color.rgb(148, 163, 184))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
                setPadding(0, dp(service, 8), 0, dp(service, 20))
            }

            val leaveBtn = Button(service).apply {
                text = "Leave Short Video"
                isAllCaps = false
                setTextColor(Color.rgb(4, 47, 46))
                background = GradientDrawable().apply {
                    cornerRadius = dp(service, 8).toFloat()
                    setColor(Color.rgb(45, 212, 191))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dp(service, 10)
                }
                setOnClickListener {
                    // Single user-triggered back action, never a loop.
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                }
            }

            val actionBtn = Button(service).apply {
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    cornerRadius = dp(service, 8).toFloat()
                    setColor(Color.rgb(30, 41, 59))
                    setStroke(dp(service, 1), Color.rgb(71, 85, 105))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
            }

            card.addView(title)
            card.addView(detail)
            card.addView(leaveBtn)
            card.addView(actionBtn)
            container.addView(card)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            )

            val added = runCatching { wm.addView(container, params) }.isSuccess
            if (!added) return

            overlayRoot = container
            titleView = title
            detailView = detail
            secondaryButton = actionBtn
        }

        titleView?.text = if (blockingState.isStrictModeActive) {
            "Strict Focus Mode Active"
        } else {
            "Daily Short-Video Limit Reached"
        }

        detailView?.text = buildDetailMessage(blockingState)

        val btn = secondaryButton
        if (btn != null) {
            when {
                blockingState.isStrictModeActive -> {
                    btn.visibility = android.view.View.GONE
                }
                blockingState.config.unlockMode == UnlockMode.MANUAL -> {
                    btn.visibility = android.view.View.VISIBLE
                    btn.isEnabled = true
                    btn.text = "Unlock Manually"
                    btn.setOnClickListener {
                        scope?.launch { blockingManager.performManualUnlock() }
                    }
                }
                blockingState.isCooldownActive -> {
                    btn.visibility = android.view.View.VISIBLE
                    btn.isEnabled = false
                    btn.text = "Cooldown (${formatMmSs(blockingState.cooldownRemainingMillis)})"
                }
                else -> {
                    btn.visibility = android.view.View.VISIBLE
                    btn.isEnabled = true
                    btn.text = "Complete Task (+5 Min)"
                    btn.setOnClickListener {
                        val intent = Intent(service, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra(EXTRA_OPEN_UNLOCK_TASK, true)
                        }
                        runCatching { service.startActivity(intent) }
                    }
                }
            }
        }
    }

    private fun hideOverlay() {
        val view = overlayRoot ?: return
        runCatching { windowManager?.removeViewImmediate(view) }
        overlayRoot = null
        titleView = null
        detailView = null
        secondaryButton = null
    }

    private fun buildDetailMessage(state: BlockingEvaluationState): String {
        return buildString {
            append("${state.todayCount} / ${state.dailyLimit} short videos today.")
            if (state.isStrictModeActive) {
                append("\nStrict mode remaining: ${formatMmSs(state.strictRemainingMillis)}")
            } else {
                append("\nStep away or complete your configured unlock option.")
            }
        }
    }

    private fun formatMmSs(millis: Long): String {
        val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()
    }

    companion object {
        const val EXTRA_OPEN_UNLOCK_TASK = "com.scrollsense.app.EXTRA_OPEN_UNLOCK_TASK"
    }
}
