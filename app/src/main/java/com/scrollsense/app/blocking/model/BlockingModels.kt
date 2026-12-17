package com.scrollsense.app.blocking.model

import com.scrollsense.app.domain.model.SupportedPlatform

enum class UnlockMode(val label: String) {
    TASK_ARITHMETIC("Solve 3 math problems"),
    TASK_SENTENCE("Type a sentence"),
    MANUAL("Manual unlock"),
}

data class BlockingConfig(
    val restrictionEnabled: Boolean = false,
    val restrictedPlatforms: Set<SupportedPlatform> = SupportedPlatform.entries.toSet(),
    val unlockMode: UnlockMode = UnlockMode.TASK_ARITHMETIC,
    val cooldownMinutes: Int = DEFAULT_COOLDOWN_MINUTES,
) {
    companion object {
        const val DEFAULT_COOLDOWN_MINUTES = 5
        const val MIN_COOLDOWN_MINUTES = 0
        const val MAX_COOLDOWN_MINUTES = 60
        const val TASK_UNLOCK_MINUTES = 5
    }
}

data class PersistedRestrictionState(
    val limitReachedDate: String? = null,
    val lastTriggeredTransitionTimestamp: Long? = null,
    val temporaryUnlockElapsedDeadlineMillis: Long? = null,
    val temporaryUnlockWallDeadlineMillis: Long? = null,
    val cooldownUntilWallMillis: Long? = null,
    val strictModeEndTimestampMillis: Long? = null,
    val manualUnlockedDate: String? = null,
)

data class BlockingEvaluationState(
    val config: BlockingConfig = BlockingConfig(),
    val todayCount: Int = 0,
    val dailyLimit: Int = 100,
    val isLimitReachedToday: Boolean = false,
    val isStrictModeActive: Boolean = false,
    val strictRemainingMillis: Long = 0L,
    val isTemporarilyUnlocked: Boolean = false,
    val unlockRemainingMillis: Long = 0L,
    val isCooldownActive: Boolean = false,
    val cooldownRemainingMillis: Long = 0L,
    val isManuallyUnlockedToday: Boolean = false,
    val warningMessage: String? = null,
) {
    val isCurrentlyRestricted: Boolean
        get() = isStrictModeActive || (
            config.restrictionEnabled &&
                isLimitReachedToday &&
                !isTemporarilyUnlocked &&
                !isManuallyUnlockedToday
            )

    fun shouldRestrictPlatform(platform: SupportedPlatform): Boolean {
        if (platform !in config.restrictedPlatforms) return false
        return isCurrentlyRestricted
    }
}
