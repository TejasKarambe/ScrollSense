package com.scrollsense.app.blocking

import com.scrollsense.app.blocking.model.BlockingConfig
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.blocking.model.PersistedRestrictionState
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.util.DateProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UnlockOutcome {
    data object Granted : UnlockOutcome
    data class Denied(val reason: String) : UnlockOutcome
}

interface BlockingManager {
    val evaluationState: Flow<BlockingEvaluationState>
    suspend fun setRestrictionEnabled(enabled: Boolean)
    suspend fun setRestrictedPlatform(platform: SupportedPlatform, restricted: Boolean)
    suspend fun setUnlockMode(mode: UnlockMode)
    suspend fun setCooldownMinutes(minutes: Int)
    suspend fun onTransitionCounted(
        todayCount: Int,
        dailyLimit: Int,
        localDate: String,
        transitionTimestampMillis: Long,
    ): Boolean
    suspend fun startStrictMode(durationMinutes: Int)
    suspend fun grantTemporaryUnlock5Min(): UnlockOutcome
    suspend fun performManualUnlock(): UnlockOutcome
    suspend fun syncLimitAndDateState()
}

@Singleton
class AndroidBlockingManager @Inject constructor(
    private val blockingPreferencesStore: BlockingPreferencesStore,
    private val usageRepository: UsageRepository,
    private val preferencesRepository: PreferencesRepository,
    private val dateProvider: DateProvider,
    private val elapsedTimeProvider: ElapsedTimeProvider,
) : BlockingManager {

    @OptIn(ExperimentalCoroutinesApi::class)
    override val evaluationState: Flow<BlockingEvaluationState> =
        blockingPreferencesStore.snapshotFlow.flatMapLatest { snapshot ->
            val hasActiveTimer = snapshot.restrictionState.strictModeEndTimestampMillis != null ||
                snapshot.restrictionState.temporaryUnlockWallDeadlineMillis != null ||
                snapshot.restrictionState.cooldownUntilWallMillis != null

            val tickerFlow = if (hasActiveTimer) {
                flow {
                    while (true) {
                        emit(Unit)
                        delay(1_000L)
                    }
                }
            } else {
                flowOf(Unit)
            }

            val today = dateProvider.currentLocalDate().toString()
            combine(
                usageRepository.observeDailyTotal(today),
                preferencesRepository.preferences,
                tickerFlow,
            ) { todayCount, prefs, _ ->
                computeEvaluationState(
                    config = snapshot.config,
                    restriction = snapshot.restrictionState,
                    todayCount = todayCount,
                    dailyLimit = prefs.dailyLimit,
                    todayDate = dateProvider.currentLocalDate().toString(),
                    nowWallMillis = dateProvider.currentTimeMillis(),
                    nowElapsedMillis = elapsedTimeProvider.elapsedRealtime(),
                )
            }
        }

    override suspend fun setRestrictionEnabled(enabled: Boolean) {
        blockingPreferencesStore.setRestrictionEnabled(enabled)
        if (!enabled) {
            blockingPreferencesStore.persistManualUnlockedDate(null)
        }
    }

    override suspend fun setRestrictedPlatform(platform: SupportedPlatform, restricted: Boolean) {
        blockingPreferencesStore.setRestrictedPlatform(platform, restricted)
    }

    override suspend fun setUnlockMode(mode: UnlockMode) {
        blockingPreferencesStore.setUnlockMode(mode)
    }

    override suspend fun setCooldownMinutes(minutes: Int) {
        blockingPreferencesStore.setCooldownMinutes(minutes)
    }

    override suspend fun onTransitionCounted(
        todayCount: Int,
        dailyLimit: Int,
        localDate: String,
        transitionTimestampMillis: Long,
    ): Boolean {
        val snapshot = blockingPreferencesStore.snapshotFlow.first()
        if (snapshot.restrictionState.lastTriggeredTransitionTimestamp == transitionTimestampMillis) {
            return false
        }
        if (dailyLimit > 0 && todayCount >= dailyLimit) {
            blockingPreferencesStore.persistLimitReached(
                localDate = localDate,
                transitionTimestampMillis = transitionTimestampMillis,
            )
            return snapshot.config.restrictionEnabled
        }
        return false
    }

    override suspend fun startStrictMode(durationMinutes: Int) {
        val safeMinutes = durationMinutes.coerceIn(1, MAX_STRICT_MODE_MINUTES)
        val endWallMillis = dateProvider.currentTimeMillis() + (safeMinutes * 60_000L)
        blockingPreferencesStore.persistStrictModeEnd(endWallMillis)
    }

    override suspend fun grantTemporaryUnlock5Min(): UnlockOutcome {
        val snapshot = blockingPreferencesStore.snapshotFlow.first()
        val nowWall = dateProvider.currentTimeMillis()
        val nowElapsed = elapsedTimeProvider.elapsedRealtime()

        val strictEnd = snapshot.restrictionState.strictModeEndTimestampMillis
        if (strictEnd != null && strictEnd > nowWall) {
            return UnlockOutcome.Denied("Strict mode is active. Cannot unlock until timer finishes.")
        }

        val cooldownUntil = snapshot.restrictionState.cooldownUntilWallMillis
        if (cooldownUntil != null && cooldownUntil > nowWall) {
            val secondsLeft = ((cooldownUntil - nowWall) / 1_000L).coerceAtLeast(1L)
            return UnlockOutcome.Denied("Cooldown active (${secondsLeft}s remaining).")
        }

        val unlockDurationMillis = BlockingConfig.TASK_UNLOCK_MINUTES * 60_000L
        val elapsedDeadline = nowElapsed + unlockDurationMillis
        val wallDeadline = nowWall + unlockDurationMillis
        val nextCooldownUntil = if (snapshot.config.cooldownMinutes > 0) {
            wallDeadline + (snapshot.config.cooldownMinutes * 60_000L)
        } else {
            null
        }

        blockingPreferencesStore.persistTemporaryUnlock(
            elapsedDeadlineMillis = elapsedDeadline,
            wallDeadlineMillis = wallDeadline,
            cooldownUntilWallMillis = nextCooldownUntil,
        )
        return UnlockOutcome.Granted
    }

    override suspend fun performManualUnlock(): UnlockOutcome {
        val snapshot = blockingPreferencesStore.snapshotFlow.first()
        val nowWall = dateProvider.currentTimeMillis()
        val strictEnd = snapshot.restrictionState.strictModeEndTimestampMillis
        if (strictEnd != null && strictEnd > nowWall) {
            return UnlockOutcome.Denied("Strict mode is active. Manual unlock is disabled.")
        }
        if (snapshot.config.unlockMode != UnlockMode.MANUAL) {
            return UnlockOutcome.Denied("Switch unlock mode to Manual unlock in Limits to unlock manually.")
        }

        val today = dateProvider.currentLocalDate().toString()
        blockingPreferencesStore.persistManualUnlockedDate(today)
        return UnlockOutcome.Granted
    }

    override suspend fun syncLimitAndDateState() {
        val snapshot = blockingPreferencesStore.snapshotFlow.first()
        val today = dateProvider.currentLocalDate().toString()
        val todayCount = usageRepository.observeDailyTotal(today).first()
        val dailyLimit = preferencesRepository.preferences.first().dailyLimit
        val nowWall = dateProvider.currentTimeMillis()

        val reachedDate = snapshot.restrictionState.limitReachedDate
        if (reachedDate != null && (reachedDate != today || todayCount < dailyLimit)) {
            blockingPreferencesStore.clearLimitReachedState()
        }

        val strictEnd = snapshot.restrictionState.strictModeEndTimestampMillis
        if (strictEnd != null && strictEnd <= nowWall) {
            blockingPreferencesStore.persistStrictModeEnd(null)
        }

        val unlockWall = snapshot.restrictionState.temporaryUnlockWallDeadlineMillis
        if (unlockWall != null && unlockWall <= nowWall) {
            blockingPreferencesStore.clearTemporaryUnlock()
        }
    }

    internal fun computeEvaluationState(
        config: BlockingConfig,
        restriction: PersistedRestrictionState,
        todayCount: Int,
        dailyLimit: Int,
        todayDate: String,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
    ): BlockingEvaluationState {
        val strictRemaining = restriction.strictModeEndTimestampMillis
            ?.let { (it - nowWallMillis).coerceAtLeast(0L) }
            ?: 0L
        val isStrictActive = strictRemaining > 0L

        val isLimitReachedToday = (dailyLimit > 0 && todayCount >= dailyLimit) ||
            (restriction.limitReachedDate == todayDate && todayCount >= dailyLimit)

        val unlockRemaining = computeUnlockRemainingMillis(
            elapsedDeadline = restriction.temporaryUnlockElapsedDeadlineMillis,
            wallDeadline = restriction.temporaryUnlockWallDeadlineMillis,
            nowElapsedMillis = nowElapsedMillis,
            nowWallMillis = nowWallMillis,
        )
        val isTempUnlocked = unlockRemaining > 0L

        val cooldownRemaining = if (!isTempUnlocked) {
            restriction.cooldownUntilWallMillis
                ?.let { (it - nowWallMillis).coerceAtLeast(0L) }
                ?: 0L
        } else {
            0L
        }
        val isCooldownActive = cooldownRemaining > 0L
        val isManuallyUnlockedToday = restriction.manualUnlockedDate == todayDate &&
            config.unlockMode == UnlockMode.MANUAL

        val warningMessage = when {
            isStrictActive -> "Strict Focus Mode active."
            config.restrictionEnabled && isLimitReachedToday && isTempUnlocked ->
                "Temporary 5-minute unlock active."
            config.restrictionEnabled && isLimitReachedToday && !isManuallyUnlockedToday ->
                "Daily limit of $dailyLimit short videos reached."
            else -> null
        }

        return BlockingEvaluationState(
            config = config,
            todayCount = todayCount,
            dailyLimit = dailyLimit,
            isLimitReachedToday = isLimitReachedToday,
            isStrictModeActive = isStrictActive,
            strictRemainingMillis = strictRemaining,
            isTemporarilyUnlocked = isTempUnlocked,
            unlockRemainingMillis = unlockRemaining,
            isCooldownActive = isCooldownActive,
            cooldownRemainingMillis = cooldownRemaining,
            isManuallyUnlockedToday = isManuallyUnlockedToday,
            warningMessage = warningMessage,
        )
    }

    private fun computeUnlockRemainingMillis(
        elapsedDeadline: Long?,
        wallDeadline: Long?,
        nowElapsedMillis: Long,
        nowWallMillis: Long,
    ): Long {
        if (elapsedDeadline == null || wallDeadline == null) return 0L
        val wallRemaining = (wallDeadline - nowWallMillis).coerceAtLeast(0L)
        if (wallRemaining == 0L) return 0L

        val elapsedRemaining = (elapsedDeadline - nowElapsedMillis).coerceAtLeast(0L)
        // If elapsedRemaining exceeds wallRemaining by >30s, the device rebooted (elapsedRealtime reset);
        // fall back to persisted wallDeadline so unlock never sticks across reboots.
        return if (elapsedRemaining > wallRemaining + REBOOT_DRIFT_THRESHOLD_MS) {
            wallRemaining
        } else {
            elapsedRemaining.coerceAtMost(MAX_UNLOCK_DURATION_MS)
        }
    }

    companion object {
        const val MAX_STRICT_MODE_MINUTES = 480
        private const val MAX_UNLOCK_DURATION_MS = 5 * 60_000L
        private const val REBOOT_DRIFT_THRESHOLD_MS = 30_000L
    }
}
