package com.scrollsense.app.blocking

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.repository.VideoCountRecord
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.presentation.blocking.UnlockTaskViewModel
import com.scrollsense.app.tracking.engine.TrackingStateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlockingManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeUsageRepository : UsageRepository {
        val dailyTotals = MutableStateFlow<Map<String, Int>>(emptyMap())

        fun setCountForDate(date: String, count: Int) {
            dailyTotals.value = dailyTotals.value.toMutableMap().apply { put(date, count) }
        }

        override suspend fun recordTransition(
            packageName: String,
            localDate: String,
            timestampMillis: Long,
            activeSessionId: Long?,
        ): Long = 1L

        override suspend fun closeSession(sessionId: Long, endTimeMillis: Long) {}

        override fun observeDailyTotal(localDate: String): Flow<Int> = MutableStateFlow(0).let {
            kotlinx.coroutines.flow.flow {
                dailyTotals.collect { map -> emit(map[localDate] ?: 0) }
            }
        }

        override fun observeDailyCountsByPlatform(localDate: String) =
            MutableStateFlow<Map<SupportedPlatform, Int>>(emptyMap())
        override fun observePackageTotalsBetween(startDate: LocalDate, endDate: LocalDate) =
            MutableStateFlow<Map<SupportedPlatform, Int>>(emptyMap())
        override fun observeDailyTotalsBetween(startDate: LocalDate, endDate: LocalDate) =
            MutableStateFlow<Map<LocalDate, Int>>(emptyMap())
        override fun observeEventsForDate(localDate: LocalDate) =
            MutableStateFlow<List<VideoCountRecord>>(emptyList())
        override fun observeAllDailyTotals() = MutableStateFlow<Map<LocalDate, Int>>(emptyMap())
        override fun observeTrackedDates() = MutableStateFlow<Set<LocalDate>>(emptySet())
        override fun observeMeasuredSessionDurationMillis(localDate: LocalDate) = MutableStateFlow(0L)
        override suspend fun exportLocalUsageJson() = "{}"
    }

    private class FakePreferencesRepository(initialLimit: Int = 10) : PreferencesRepository {
        val state = MutableStateFlow(UserPreferences(dailyLimit = initialLimit))
        override val preferences: Flow<UserPreferences> = state
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override suspend fun setPlatformSelected(platform: SupportedPlatform, selected: Boolean) {}
        override suspend fun setDailyLimit(limit: Int) {
            state.value = state.value.copy(dailyLimit = limit)
        }
        override suspend fun setAcceptedDisclosureVersion(version: Int) {}
        override suspend fun setThemeMode(themeMode: ThemeMode) {}
        override suspend fun setFloatingCounterEnabled(enabled: Boolean) {}
        override suspend fun setNotificationsEnabled(enabled: Boolean) {}
        override suspend fun setOverlayPosition(xFraction: Float, yFraction: Float) {}
        override suspend fun markApproachingNotified(localDate: String) {}
        override suspend fun markLimitReachedNotified(localDate: String) {}
        override suspend fun markSummaryNotified(localDate: String) {}
        override suspend fun setLastKnownServiceConnected(connected: Boolean) {}
    }

    private class MutableClocks(
        var localDate: LocalDate = LocalDate.of(2026, 12, 17),
        var wallMillis: Long = 1_700_000_000_000L,
        var elapsedMillis: Long = 100_000L,
    ) {
        val dateProvider = object : DateProvider {
            override fun currentLocalDate(): LocalDate = localDate
            override fun currentTimeMillis(): Long = wallMillis
            override fun currentZoneId(): ZoneId = ZoneOffset.UTC
        }
        val elapsedProvider = object : ElapsedTimeProvider {
            override fun elapsedRealtime(): Long = elapsedMillis
        }
    }

    private fun createStore(scope: CoroutineScope, file: File): BlockingPreferencesStore {
        val ds = PreferenceDataStoreFactory.createWithPath(
            scope = scope,
            produceFile = { file.absolutePath.toPath() },
        )
        return BlockingPreferencesStore(ds)
    }

    private fun createManager(
        store: BlockingPreferencesStore,
        usageRepo: FakeUsageRepository,
        prefsRepo: FakePreferencesRepository,
        clocks: MutableClocks,
    ): AndroidBlockingManager = AndroidBlockingManager(
        blockingPreferencesStore = store,
        usageRepository = usageRepo,
        preferencesRepository = prefsRepo,
        dateProvider = clocks.dateProvider,
        elapsedTimeProvider = clocks.elapsedProvider,
    )

    @Test
    fun `limit reached triggers restriction once per transition and ignores duplicate`() = runTest {
        val file = File(tempFolder.newFolder(), "limit_reached.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        val manager = createManager(createStore(backgroundScope, file), usageRepo, prefsRepo, clocks)

        manager.setRestrictionEnabled(true)
        usageRepo.setCountForDate("2026-12-17", 4)
        val beforeLimit = manager.onTransitionCounted(4, 5, "2026-12-17", 1_000L)
        assertFalse(beforeLimit)
        assertFalse(manager.evaluationState.first().isCurrentlyRestricted)

        usageRepo.setCountForDate("2026-12-17", 5)
        val atLimit = manager.onTransitionCounted(5, 5, "2026-12-17", 2_000L)
        assertTrue(atLimit)
        assertTrue(manager.evaluationState.first().isCurrentlyRestricted)
        assertTrue(manager.evaluationState.first().shouldRestrictPlatform(SupportedPlatform.YOUTUBE))

        // Same transition timestamp should not fire duplicate action
        val duplicate = manager.onTransitionCounted(5, 5, "2026-12-17", 2_000L)
        assertFalse(duplicate)
    }

    @Test
    fun `limit reset clears restriction when daily limit raised or date rolls over`() = runTest {
        val file = File(tempFolder.newFolder(), "limit_reset.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        val manager = createManager(createStore(backgroundScope, file), usageRepo, prefsRepo, clocks)

        manager.setRestrictionEnabled(true)
        usageRepo.setCountForDate("2026-12-17", 5)
        manager.onTransitionCounted(5, 5, "2026-12-17", 2_000L)
        assertTrue(manager.evaluationState.first().isCurrentlyRestricted)

        // Raise limit above today's count -> reset
        prefsRepo.setDailyLimit(20)
        manager.syncLimitAndDateState()
        assertFalse(manager.evaluationState.first().isCurrentlyRestricted)
        assertFalse(manager.evaluationState.first().isLimitReachedToday)

        // Hit new limit, then roll date forward -> resets for new local day
        usageRepo.setCountForDate("2026-12-17", 20)
        manager.onTransitionCounted(20, 20, "2026-12-17", 3_000L)
        assertTrue(manager.evaluationState.first().isCurrentlyRestricted)

        clocks.localDate = LocalDate.of(2026, 12, 18)
        usageRepo.setCountForDate("2026-12-18", 0)
        manager.syncLimitAndDateState()
        assertFalse(manager.evaluationState.first().isCurrentlyRestricted)
    }

    @Test
    fun `task success grants 5 minute unlock and enforces cooldown after expiry`() = runTest {
        val file = File(tempFolder.newFolder(), "task_success.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        val manager = createManager(createStore(backgroundScope, file), usageRepo, prefsRepo, clocks)

        manager.setRestrictionEnabled(true)
        manager.setCooldownMinutes(3)
        usageRepo.setCountForDate("2026-12-17", 5)
        manager.onTransitionCounted(5, 5, "2026-12-17", 2_000L)

        val outcome = manager.grantTemporaryUnlock5Min()
        assertEquals(UnlockOutcome.Granted, outcome)

        val unlockedState = manager.evaluationState.first()
        assertTrue(unlockedState.isTemporarilyUnlocked)
        assertFalse(unlockedState.isCurrentlyRestricted)
        assertEquals(5 * 60_000L, unlockedState.unlockRemainingMillis)

        // Advance 5 minutes -> unlock expires, restriction resumes and cooldown blocks immediate re-unlock
        clocks.elapsedMillis += 5 * 60_000L + 1_000L
        clocks.wallMillis += 5 * 60_000L + 1_000L
        val expiredState = manager.evaluationState.first()
        assertFalse(expiredState.isTemporarilyUnlocked)
        assertTrue(expiredState.isCurrentlyRestricted)
        assertTrue(expiredState.isCooldownActive)

        val deniedDuringCooldown = manager.grantTemporaryUnlock5Min()
        assertTrue(deniedDuringCooldown is UnlockOutcome.Denied)
    }

    @Test
    fun `task failure keeps restriction active and displays explicit error`() = runTest(testDispatcher) {
        val file = File(tempFolder.newFolder(), "task_failure.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        val manager = createManager(createStore(backgroundScope, file), usageRepo, prefsRepo, clocks)

        manager.setRestrictionEnabled(true)
        manager.setUnlockMode(UnlockMode.TASK_SENTENCE)
        usageRepo.setCountForDate("2026-12-17", 5)
        manager.onTransitionCounted(5, 5, "2026-12-17", 2_000L)

        val viewModel = UnlockTaskViewModel(manager, TaskUnlockManager())
        val loadedState = viewModel.uiState.first { !it.isLoading }
        assertNotNull(loadedState.challenge)

        viewModel.onSentenceInputChanged("wrong sentence")
        viewModel.submitSolution()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.unlockSucceeded)
        assertNotNull(viewModel.uiState.value.errorMessage)
        assertTrue(manager.evaluationState.first().isCurrentlyRestricted)
        assertFalse(manager.evaluationState.first().isTemporarilyUnlocked)
    }

    @Test
    fun `strict mode persists end timestamp shows remaining time and blocks task or manual unlock`() = runTest {
        val file = File(tempFolder.newFolder(), "strict_mode.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 100)
        val manager = createManager(createStore(backgroundScope, file), usageRepo, prefsRepo, clocks)

        manager.setUnlockMode(UnlockMode.MANUAL)
        manager.startStrictMode(durationMinutes = 15)

        val active = manager.evaluationState.first()
        assertTrue(active.isStrictModeActive)
        assertTrue(active.isCurrentlyRestricted)
        assertEquals(15 * 60_000L, active.strictRemainingMillis)
        assertTrue(manager.grantTemporaryUnlock5Min() is UnlockOutcome.Denied)
        assertTrue(manager.performManualUnlock() is UnlockOutcome.Denied)

        // Expire strict mode
        clocks.wallMillis += 15 * 60_000L + 500L
        manager.syncLimitAndDateState()
        val ended = manager.evaluationState.first()
        assertFalse(ended.isStrictModeActive)
        assertFalse(ended.isCurrentlyRestricted)
        assertNull(ended.warningMessage)
    }

    @Test
    fun `application restart preserves persisted restriction strict mode and temporary unlock`() = runTest {
        val file = File(tempFolder.newFolder(), "app_restart.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        usageRepo.setCountForDate("2026-12-17", 5)

        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val manager1 = createManager(createStore(scope1, file), usageRepo, prefsRepo, clocks)
        manager1.setRestrictionEnabled(true)
        manager1.onTransitionCounted(5, 5, "2026-12-17", 2_000L)
        assertEquals(UnlockOutcome.Granted, manager1.grantTemporaryUnlock5Min())
        manager1.startStrictMode(durationMinutes = 30)
        scope1.coroutineContext[Job]?.cancelAndJoin()

        // Simulate new app process recreating Store & BlockingManager from same DataStore file
        clocks.wallMillis += 60_000L
        clocks.elapsedMillis += 60_000L
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val manager2 = createManager(createStore(scope2, file), usageRepo, prefsRepo, clocks)
            val restored = manager2.evaluationState.first()
            assertTrue(restored.config.restrictionEnabled)
            assertTrue(restored.isStrictModeActive)
            assertEquals(29 * 60_000L, restored.strictRemainingMillis)
            assertTrue(restored.isTemporarilyUnlocked)
            assertEquals(4 * 60_000L, restored.unlockRemainingMillis)
        } finally {
            scope2.coroutineContext[Job]?.cancelAndJoin()
        }
    }

    @Test
    fun `device restart resets elapsedRealtime and falls back safely to wall deadline`() = runTest {
        val file = File(tempFolder.newFolder(), "device_reboot.preferences_pb")
        val clocks = MutableClocks(elapsedMillis = 500_000L)
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        usageRepo.setCountForDate("2026-12-17", 5)

        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val manager1 = createManager(createStore(scope1, file), usageRepo, prefsRepo, clocks)
        manager1.setRestrictionEnabled(true)
        manager1.onTransitionCounted(5, 5, "2026-12-17", 2_000L)
        assertEquals(UnlockOutcome.Granted, manager1.grantTemporaryUnlock5Min())
        scope1.coroutineContext[Job]?.cancelAndJoin()

        // Simulate reboot: wall clock advances 3 minutes, but elapsedRealtime resets near 0 (5_000ms)
        clocks.wallMillis += 3 * 60_000L
        clocks.elapsedMillis = 5_000L
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val manager2 = createManager(createStore(scope2, file), usageRepo, prefsRepo, clocks)
            val postReboot = manager2.evaluationState.first()
            assertTrue(postReboot.isTemporarilyUnlocked)
            assertEquals(2 * 60_000L, postReboot.unlockRemainingMillis)

            // Advance past remaining 2 minutes -> temporary unlock ends and restriction resumes
            clocks.wallMillis += 2 * 60_000L + 1_000L
            clocks.elapsedMillis += 2 * 60_000L + 1_000L
            val expiredAfterReboot = manager2.evaluationState.first()
            assertFalse(expiredAfterReboot.isTemporarilyUnlocked)
            assertTrue(expiredAfterReboot.isCurrentlyRestricted)
        } finally {
            scope2.coroutineContext[Job]?.cancelAndJoin()
        }
    }

    @Test
    fun `accessibility disabled keeps restriction state intact while overlay cannot display`() = runTest {
        val file = File(tempFolder.newFolder(), "a11y_disabled.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        val manager = createManager(createStore(backgroundScope, file), usageRepo, prefsRepo, clocks)

        manager.setRestrictionEnabled(true)
        usageRepo.setCountForDate("2026-12-17", 5)
        manager.onTransitionCounted(5, 5, "2026-12-17", 2_000L)

        val trackingStateManager = TrackingStateManager()
        trackingStateManager.setServiceConnected(false)
        trackingStateManager.setActiveTargetPlatform(SupportedPlatform.YOUTUBE)

        val eval = manager.evaluationState.first()
        assertTrue(eval.isCurrentlyRestricted)
        assertFalse(trackingStateManager.state.value.serviceConnected)
    }

    @Test
    fun `manual unlock lifts restriction for today only when unlock mode is MANUAL`() = runTest {
        val file = File(tempFolder.newFolder(), "manual_unlock.preferences_pb")
        val clocks = MutableClocks()
        val usageRepo = FakeUsageRepository()
        val prefsRepo = FakePreferencesRepository(initialLimit = 5)
        val manager = createManager(createStore(backgroundScope, file), usageRepo, prefsRepo, clocks)

        manager.setRestrictionEnabled(true)
        usageRepo.setCountForDate("2026-12-17", 5)
        manager.onTransitionCounted(5, 5, "2026-12-17", 2_000L)

        // Denied when unlock mode is still TASK_ARITHMETIC
        assertTrue(manager.performManualUnlock() is UnlockOutcome.Denied)
        assertTrue(manager.evaluationState.first().isCurrentlyRestricted)

        // Switch to MANUAL -> unlock succeeds for today
        manager.setUnlockMode(UnlockMode.MANUAL)
        assertEquals(UnlockOutcome.Granted, manager.performManualUnlock())
        val unlocked = manager.evaluationState.first()
        assertTrue(unlocked.isManuallyUnlockedToday)
        assertFalse(unlocked.isCurrentlyRestricted)
    }
}
