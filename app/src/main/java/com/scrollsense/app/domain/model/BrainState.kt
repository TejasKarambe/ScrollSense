package com.scrollsense.app.domain.model

import com.scrollsense.app.core.constants.BrainThresholds

enum class BrainState(
    val label: String,
    val message: String,
) {
    HEALTHY(
        label = "Healthy",
        message = "Sharp focus and calm attention. Keep your scrolling intentional.",
    ),
    TIRED(
        label = "Tired",
        message = "Mental energy is dipping. A short screen break will help.",
    ),
    CRACKING(
        label = "Cracking",
        message = "Rapid clips are straining focus. Consider pausing now.",
    ),
    DAMAGED(
        label = "Damaged",
        message = "Heavy consumption today. Step away to give your mind rest.",
    ),
    GONE(
        label = "Gone",
        message = "Attention is overloaded. Put the phone down and reset.",
    );

    companion object {
        fun fromDailyCount(count: Int): BrainState {
            val safeCount = count.coerceAtLeast(0)
            return when {
                safeCount <= BrainThresholds.HEALTHY_MAX -> HEALTHY
                safeCount <= BrainThresholds.TIRED_MAX -> TIRED
                safeCount <= BrainThresholds.CRACKING_MAX -> CRACKING
                safeCount <= BrainThresholds.DAMAGED_MAX -> DAMAGED
                else -> GONE
            }
        }
    }
}
